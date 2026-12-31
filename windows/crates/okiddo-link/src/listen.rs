//! Live changes from the server, over one connection. After a break it connects again and carries
//! on from where it was, so nothing is read twice and nothing is missed.

use crate::LinkError;
use crate::proto::{
    Change, ChangeType, CollectionSelector, DocumentsTarget, FieldReference, ListenRequest, ListenResponse, Order,
    QueryTarget, StructuredQuery, Target, TargetEdit, TargetType,
};
use crate::store::{Doc, Store};
use std::collections::BTreeMap;
use std::time::Duration;
use tokio::sync::mpsc;
use tokio_stream::StreamExt;
use tokio_stream::wrappers::ReceiverStream;
use tonic::codegen::http::uri::PathAndQuery;
use tonic_prost::ProstCodec;

const FIRST_WAIT: Duration = Duration::from_millis(500);
/// The longest wait between tries. Short, so extra time arrives soon after the internet is back.
const LONGEST_WAIT: Duration = Duration::from_secs(15);

/// What to follow.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Watch {
    Document(String),
    Collection {
        path: String,
        newest_by: Option<(String, i32)>,
    },
}

/// Something that changed. The documents are the whole current set, not the difference.
#[derive(Debug, Clone, PartialEq)]
pub enum Event {
    /// [watch] is its place in the list given to [follow].
    Docs {
        watch: usize,
        docs: Vec<Doc>,
    },
    /// The rules refuse this one now: the device was unlinked, or signed out.
    Refused {
        watch: usize,
    },
    /// Everything is up to date with the server.
    Online,
    Offline,
    /// The account is gone.
    SignedOut,
}

#[derive(Default)]
struct Followed {
    docs: BTreeMap<String, Doc>,
    resume: Vec<u8>,
    current: bool,
    changed: bool,
    /// The documents were reported at least once.
    told: bool,
    refused: bool,
}

struct Listener {
    store: Store,
    watches: Vec<Watch>,
    state: Vec<Followed>,
    out: mpsc::Sender<Event>,
    online: bool,
}

/// Follows [watches] until the receiver is dropped.
pub fn follow(store: Store, watches: Vec<Watch>) -> mpsc::Receiver<Event> {
    let (out, events) = mpsc::channel(64);
    let state = watches.iter().map(|_| Followed::default()).collect();
    tokio::spawn(
        Listener {
            store,
            watches,
            state,
            out,
            online: false,
        }
        .run(),
    );
    events
}

/// Whoever was listening has gone.
struct Closed;

impl Listener {
    async fn run(mut self) {
        let mut wait = FIRST_WAIT;
        let listener = self.out.clone();
        loop {
            let ended = tokio::select! {
                ended = self.connected() => ended,
                () = listener.closed() => return,
            };
            let Ok(error) = ended else { return };
            if self.online {
                wait = FIRST_WAIT;
                self.online = false;
                if self.out.send(Event::Offline).await.is_err() {
                    return;
                }
            }
            if error == LinkError::SignedOut {
                // Once more with a new token; if the account is gone, asking for one says so.
                self.store.auth.forget_token().await;
                if self.store.auth.id_token().await == Err(LinkError::SignedOut) {
                    let _ = self.out.send(Event::SignedOut).await;
                    return;
                }
            }
            tokio::time::sleep(wait).await;
            wait = (wait * 2).min(LONGEST_WAIT);
        }
    }

    fn add(&self, i: usize) -> ListenRequest {
        let target_type = match &self.watches[i] {
            Watch::Document(path) => TargetType::Documents(DocumentsTarget {
                documents: vec![self.store.name(path)],
            }),
            Watch::Collection { path, newest_by } => {
                let (parent, collection_id) = self.store.split(path);
                let order = |(field, _): &(String, i32)| Order {
                    field: Some(FieldReference {
                        field_path: field.clone(),
                    }),
                    direction: 2,
                };
                let query = StructuredQuery {
                    from: vec![CollectionSelector { collection_id }],
                    order_by: newest_by.iter().map(order).collect(),
                    limit: newest_by.as_ref().map(|(_, n)| *n),
                };
                TargetType::Query(QueryTarget {
                    parent,
                    structured_query: Some(query),
                })
            }
        };
        let target = Target {
            target_type: Some(target_type),
            resume_token: self.state[i].resume.clone(),
            target_id: i as i32 + 1,
        };
        ListenRequest {
            database: self.store.config.database(),
            target_change: Some(TargetEdit::Add(target)),
        }
    }

    /// One connection, from start to break.
    async fn connected(&mut self) -> Result<LinkError, Closed> {
        let (edits, to_server) = mpsc::channel(self.watches.len() + 8);
        for i in 0..self.watches.len() {
            self.state[i].current = false;
            if !self.state[i].refused {
                let _ = edits.send(self.add(i)).await;
            }
        }
        let opened = async {
            let request = self.store.request(ReceiverStream::new(to_server)).await?;
            let mut grpc = self.store.grpc().await?;
            let method = PathAndQuery::from_static("/google.firestore.v1.Firestore/Listen");
            let codec = ProstCodec::<ListenRequest, ListenResponse>::default();
            grpc.streaming(request, method, codec).await.map_err(LinkError::from)
        };
        let mut answers = match opened.await {
            Ok(response) => response.into_inner(),
            Err(e) => return Ok(e),
        };
        while let Some(answer) = answers.next().await {
            match answer {
                Ok(ListenResponse { change: Some(change) }) => {
                    for i in self.apply(change).await? {
                        // The server's count differs from ours: read that one again from the start.
                        let remove = ListenRequest {
                            database: self.store.config.database(),
                            target_change: Some(TargetEdit::Remove(i as i32 + 1)),
                        };
                        if edits.send(remove).await.is_err() || edits.send(self.add(i)).await.is_err() {
                            return Ok(LinkError::Offline("the connection closed".into()));
                        }
                    }
                }
                Ok(_) => {}
                Err(status) => return Ok(status.into()),
            }
        }
        Ok(LinkError::Offline("the server closed the connection".into()))
    }

    fn targets(&self, ids: &[i32]) -> Vec<usize> {
        if ids.is_empty() {
            return (0..self.watches.len()).collect();
        }
        ids.iter()
            .filter_map(|id| usize::try_from(id - 1).ok())
            .filter(|i| *i < self.watches.len())
            .collect()
    }

    /// Takes in one message; gives the watches that must be read again from the start.
    async fn apply(&mut self, change: Change) -> Result<Vec<usize>, Closed> {
        match change {
            Change::Document(c) => {
                if let Some(d) = &c.document {
                    if !c.target_ids.is_empty() {
                        for i in self.targets(&c.target_ids) {
                            self.state[i].docs.insert(d.name.clone(), Doc::from_proto(d));
                            self.state[i].changed = true;
                        }
                    }
                    self.drop_doc(&d.name, &c.removed_target_ids);
                }
            }
            Change::Delete(d) => self.drop_doc(&d.document, &d.removed_target_ids),
            Change::Remove(d) => self.drop_doc(&d.document, &d.removed_target_ids),
            Change::Filter(f) => {
                let again = self
                    .targets(&[f.target_id])
                    .into_iter()
                    .find(|&i| usize::try_from(f.count).is_ok_and(|n| n != self.state[i].docs.len()));
                if let Some(i) = again {
                    self.state[i] = Followed {
                        told: self.state[i].told,
                        ..Followed::default()
                    };
                    return Ok(vec![i]);
                }
            }
            Change::Target(t) => self.target_change(t).await?,
        }
        Ok(Vec::new())
    }

    fn drop_doc(&mut self, name: &str, ids: &[i32]) {
        if ids.is_empty() {
            return;
        }
        for i in self.targets(ids) {
            self.state[i].changed |= self.state[i].docs.remove(name).is_some();
        }
    }

    async fn target_change(&mut self, t: crate::proto::TargetChange) -> Result<(), Closed> {
        let which = self.targets(&t.target_ids);
        match t.target_change_type() {
            ChangeType::Remove => {
                if let Some(cause) = t.cause {
                    for i in which {
                        // 7 is "permission denied". Anything else is tried again with the next connection.
                        if cause.code == 7 && !self.state[i].refused {
                            self.state[i].refused = true;
                            self.send(Event::Refused { watch: i }).await?;
                        }
                    }
                }
                return Ok(());
            }
            ChangeType::Reset => {
                for &i in &which {
                    self.state[i].docs.clear();
                    self.state[i].current = false;
                    self.state[i].changed = true;
                }
            }
            ChangeType::Current => which.iter().for_each(|&i| self.state[i].current = true),
            ChangeType::NoChange | ChangeType::Add => {}
        }
        if !t.resume_token.is_empty() {
            for &i in &which {
                self.state[i].resume.clone_from(&t.resume_token);
            }
        }
        // A read time with no targets named is the server saying "everything so far belongs together".
        if t.target_ids.is_empty() && t.read_time.is_some() {
            self.tell().await?;
        }
        Ok(())
    }

    async fn tell(&mut self) -> Result<(), Closed> {
        for i in 0..self.state.len() {
            let f = &mut self.state[i];
            if f.current && (f.changed || !f.told) {
                f.changed = false;
                f.told = true;
                let docs = f.docs.values().cloned().collect();
                self.send(Event::Docs { watch: i, docs }).await?;
            }
        }
        if !self.online && self.state.iter().all(|f| f.current || f.refused) {
            self.online = true;
            self.send(Event::Online).await?;
        }
        Ok(())
    }

    async fn send(&self, event: Event) -> Result<(), Closed> {
        self.out.send(event).await.map_err(|_| Closed)
    }
}
