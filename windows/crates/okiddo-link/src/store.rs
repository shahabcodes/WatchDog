//! Reading and writing Firestore documents with the child's sign-in.

use crate::auth::Auth;
use crate::proto::{
    CommitRequest, CommitResponse, Document, DocumentMask, GetDocumentRequest, ListDocumentsRequest,
    ListDocumentsResponse, Operation, Write,
};
use crate::value::{fields_to_json, object_fields};
use crate::{Config, LinkError};
use serde_json::{Map, Value as Json};
use std::sync::Arc;
use std::time::Duration;
use tonic::codegen::http::uri::PathAndQuery;
use tonic::transport::{Channel, ClientTlsConfig, Endpoint};
use tonic_prost::ProstCodec;

const ANSWER_WITHIN: Duration = Duration::from_secs(20);
const PAGE: i32 = 200;

/// One document as read: the last part of its path, and its fields as JSON.
#[derive(Debug, Clone, PartialEq)]
pub struct Doc {
    pub id: String,
    pub fields: Json,
}

impl Doc {
    pub(crate) fn from_proto(d: &Document) -> Self {
        Self {
            id: d.name.rsplit('/').next().unwrap_or_default().into(),
            fields: fields_to_json(&d.fields),
        }
    }
}

/// How a write treats what is already there.
pub enum Put {
    /// The document becomes exactly this.
    Replace,
    /// Only these field paths change; one that isn't in the data is removed.
    Fields(Vec<String>),
}

#[derive(Clone)]
pub struct Store {
    pub(crate) config: Config,
    pub(crate) auth: Arc<Auth>,
    channel: Channel,
}

/// A path part that isn't a plain name has to be quoted in a field path.
pub fn quote(part: &str) -> String {
    let plain = part.chars().all(|c| c.is_ascii_alphanumeric() || c == '_')
        && !part.starts_with(|c: char| c.is_ascii_digit())
        && !part.is_empty();
    if plain {
        part.into()
    } else {
        format!("`{}`", part.replace('\\', "\\\\").replace('`', "\\`"))
    }
}

impl Store {
    /// Connects on first use, and again by itself after a break.
    pub fn new(config: Config, auth: Arc<Auth>) -> Result<Self, LinkError> {
        let other = |e: tonic::transport::Error| LinkError::Other(e.to_string());
        let mut endpoint = Endpoint::from_shared(config.firestore_url())
            .map_err(other)?
            .connect_timeout(Duration::from_secs(10))
            .http2_keep_alive_interval(Duration::from_secs(30))
            .keep_alive_timeout(Duration::from_secs(10))
            .tcp_nodelay(true);
        if config.emulator.is_none() {
            endpoint = endpoint
                .tls_config(ClientTlsConfig::new().with_native_roots())
                .map_err(other)?;
        }
        Ok(Self {
            channel: endpoint.connect_lazy(),
            config,
            auth,
        })
    }

    pub(crate) fn name(&self, path: &str) -> String {
        format!("{}/documents/{path}", self.config.database())
    }

    pub(crate) async fn request<T>(&self, message: T) -> Result<tonic::Request<T>, LinkError> {
        let mut request = tonic::Request::new(message);
        let bad = |_| LinkError::Other("a header could not be made".into());
        let bearer = format!("Bearer {}", self.auth.id_token().await?);
        let database = self.config.database();
        request
            .metadata_mut()
            .insert("authorization", bearer.parse().map_err(bad)?);
        request
            .metadata_mut()
            .insert("google-cloud-resource-prefix", database.parse().map_err(bad)?);
        request.metadata_mut().insert(
            "x-goog-request-params",
            format!("database={database}").parse().map_err(bad)?,
        );
        Ok(request)
    }

    pub(crate) async fn grpc(&self) -> Result<tonic::client::Grpc<Channel>, LinkError> {
        let mut grpc = tonic::client::Grpc::new(self.channel.clone());
        grpc.ready().await.map_err(|e| LinkError::Offline(e.to_string()))?;
        Ok(grpc)
    }

    async fn unary<Q, A>(&self, method: &'static str, message: Q) -> Result<A, LinkError>
    where
        Q: prost::Message + 'static,
        A: prost::Message + Default + 'static,
    {
        let call = async {
            let mut request = self.request(message).await?;
            request.set_timeout(ANSWER_WITHIN);
            let mut grpc = self.grpc().await?;
            let answer = grpc
                .unary(
                    request,
                    PathAndQuery::from_static(method),
                    ProstCodec::<Q, A>::default(),
                )
                .await;
            answer.map(tonic::Response::into_inner).map_err(LinkError::from)
        };
        let out = tokio::time::timeout(ANSWER_WITHIN, call)
            .await
            .unwrap_or_else(|_| Err(LinkError::Offline("no answer in time".into())));
        if out.as_ref().is_err_and(|e| *e == LinkError::SignedOut) {
            self.auth.forget_token().await;
        }
        out
    }

    /// None when there is no such document.
    pub async fn get(&self, path: &str) -> Result<Option<Doc>, LinkError> {
        let request = GetDocumentRequest { name: self.name(path) };
        match self
            .unary::<_, Document>("/google.firestore.v1.Firestore/GetDocument", request)
            .await
        {
            Ok(d) => Ok(Some(Doc::from_proto(&d))),
            Err(LinkError::NotFound) => Ok(None),
            Err(e) => Err(e),
        }
    }

    /// Every document of the collection at [path].
    pub async fn list(&self, path: &str) -> Result<Vec<Doc>, LinkError> {
        let (parent, collection) = self.split(path);
        let mut out = Vec::new();
        let mut page_token = String::new();
        loop {
            let request = ListDocumentsRequest {
                parent: parent.clone(),
                collection_id: collection.clone(),
                page_size: PAGE,
                page_token,
            };
            let page: ListDocumentsResponse = self
                .unary("/google.firestore.v1.Firestore/ListDocuments", request)
                .await?;
            out.extend(page.documents.iter().map(Doc::from_proto));
            if page.next_page_token.is_empty() {
                return Ok(out);
            }
            page_token = page.next_page_token;
        }
    }

    /// (the parent's full name, the collection's id)
    pub(crate) fn split(&self, path: &str) -> (String, String) {
        match path.rsplit_once('/') {
            Some((parent, id)) => (self.name(parent), id.into()),
            None => (format!("{}/documents", self.config.database()), path.into()),
        }
    }

    pub async fn commit(&self, writes: Vec<Write>) -> Result<(), LinkError> {
        let request = CommitRequest {
            database: self.config.database(),
            writes,
        };
        self.unary::<_, CommitResponse>("/google.firestore.v1.Firestore/Commit", request)
            .await
            .map(drop)
    }

    pub fn write(&self, path: &str, data: &Map<String, Json>, put: Put) -> Write {
        let document = Document {
            name: self.name(path),
            fields: object_fields(data),
        };
        let update_mask = match put {
            Put::Replace => None,
            Put::Fields(field_paths) => Some(DocumentMask { field_paths }),
        };
        Write {
            operation: Some(Operation::Update(document)),
            update_mask,
            current_document: None,
        }
    }

    /// As [Store::write], with one field that must be a real date for the server.
    pub fn write_with_time(&self, path: &str, data: &Map<String, Json>, field: &str, millis: i64) -> Write {
        let mut write = self.write(path, data, Put::Replace);
        if let Some(Operation::Update(d)) = &mut write.operation {
            d.fields.insert(field.into(), crate::value::time(millis));
        }
        write
    }

    pub async fn put(&self, path: &str, data: &Map<String, Json>, put: Put) -> Result<(), LinkError> {
        self.commit(vec![self.write(path, data, put)]).await
    }

    pub async fn delete(&self, path: &str) -> Result<(), LinkError> {
        let operation = Some(Operation::Delete(self.name(path)));
        self.commit(vec![Write {
            operation,
            update_mask: None,
            current_document: None,
        }])
        .await
    }

    /// A new document's name, as the phones' library makes them: 20 letters and digits.
    pub fn new_id() -> Result<String, LinkError> {
        const LETTERS: &[u8] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        let mut out = String::with_capacity(20);
        while out.len() < 20 {
            let mut bytes = [0u8; 32];
            getrandom::fill(&mut bytes).map_err(|_| LinkError::Other("no random bytes".into()))?;
            // 248 is the largest multiple of 62 in a byte, so every letter is as likely.
            let picks = bytes
                .iter()
                .filter(|&&b| b < 248)
                .map(|b| char::from(LETTERS[usize::from(b % 62)]));
            out.extend(picks.take(20 - out.len()));
        }
        Ok(out)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn odd_field_names_are_quoted() {
        assert_eq!(quote("device"), "device");
        assert_eq!(quote("win.game"), "`win.game`");
        assert_eq!(quote("2nd"), "`2nd`");
    }

    #[test]
    fn new_ids_look_like_firestores() {
        let id = Store::new_id().unwrap();
        assert_eq!(id.len(), 20);
        assert!(id.chars().all(|c| c.is_ascii_alphanumeric()));
        assert_ne!(id, Store::new_id().unwrap());
    }
}
