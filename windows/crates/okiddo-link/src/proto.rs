//! The part of `google.firestore.v1` Okiddo uses, written out by hand so the build needs no
//! protobuf compiler. The tag numbers are the published interface's.

use std::collections::HashMap;

#[derive(Clone, PartialEq, prost::Message)]
pub struct Timestamp {
    #[prost(int64, tag = "1")]
    pub seconds: i64,
    #[prost(int32, tag = "2")]
    pub nanos: i32,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Value {
    #[prost(oneof = "Kind", tags = "11, 1, 2, 3, 10, 17, 18, 5, 9, 6")]
    pub kind: Option<Kind>,
}

#[derive(Clone, PartialEq, prost::Oneof)]
pub enum Kind {
    #[prost(int32, tag = "11")]
    Null(i32),
    #[prost(bool, tag = "1")]
    Bool(bool),
    #[prost(int64, tag = "2")]
    Int(i64),
    #[prost(double, tag = "3")]
    Double(f64),
    #[prost(message, tag = "10")]
    Time(Timestamp),
    #[prost(string, tag = "17")]
    Text(String),
    #[prost(bytes = "vec", tag = "18")]
    Bytes(Vec<u8>),
    #[prost(string, tag = "5")]
    Reference(String),
    #[prost(message, tag = "9")]
    Array(ArrayValue),
    #[prost(message, tag = "6")]
    Map(MapValue),
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct ArrayValue {
    #[prost(message, repeated, tag = "1")]
    pub values: Vec<Value>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct MapValue {
    #[prost(map = "string, message", tag = "1")]
    pub fields: HashMap<String, Value>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Document {
    #[prost(string, tag = "1")]
    pub name: String,
    #[prost(map = "string, message", tag = "2")]
    pub fields: HashMap<String, Value>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct DocumentMask {
    #[prost(string, repeated, tag = "1")]
    pub field_paths: Vec<String>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Precondition {
    #[prost(bool, optional, tag = "1")]
    pub exists: Option<bool>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Write {
    #[prost(oneof = "Operation", tags = "1, 2")]
    pub operation: Option<Operation>,
    #[prost(message, optional, tag = "3")]
    pub update_mask: Option<DocumentMask>,
    #[prost(message, optional, tag = "4")]
    pub current_document: Option<Precondition>,
}

#[derive(Clone, PartialEq, prost::Oneof)]
pub enum Operation {
    #[prost(message, tag = "1")]
    Update(Document),
    #[prost(string, tag = "2")]
    Delete(String),
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct CommitRequest {
    #[prost(string, tag = "1")]
    pub database: String,
    #[prost(message, repeated, tag = "2")]
    pub writes: Vec<Write>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct CommitResponse {}

#[derive(Clone, PartialEq, prost::Message)]
pub struct GetDocumentRequest {
    #[prost(string, tag = "1")]
    pub name: String,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct ListDocumentsRequest {
    #[prost(string, tag = "1")]
    pub parent: String,
    #[prost(string, tag = "2")]
    pub collection_id: String,
    #[prost(int32, tag = "3")]
    pub page_size: i32,
    #[prost(string, tag = "4")]
    pub page_token: String,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct ListDocumentsResponse {
    #[prost(message, repeated, tag = "1")]
    pub documents: Vec<Document>,
    #[prost(string, tag = "2")]
    pub next_page_token: String,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct CollectionSelector {
    #[prost(string, tag = "2")]
    pub collection_id: String,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct FieldReference {
    #[prost(string, tag = "2")]
    pub field_path: String,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Order {
    #[prost(message, optional, tag = "1")]
    pub field: Option<FieldReference>,
    /// 1 ascending, 2 descending.
    #[prost(int32, tag = "2")]
    pub direction: i32,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct StructuredQuery {
    #[prost(message, repeated, tag = "2")]
    pub from: Vec<CollectionSelector>,
    #[prost(message, repeated, tag = "4")]
    pub order_by: Vec<Order>,
    /// `google.protobuf.Int32Value`.
    #[prost(message, optional, tag = "5")]
    pub limit: Option<i32>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct QueryTarget {
    #[prost(string, tag = "1")]
    pub parent: String,
    #[prost(message, optional, tag = "2")]
    pub structured_query: Option<StructuredQuery>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct DocumentsTarget {
    #[prost(string, repeated, tag = "2")]
    pub documents: Vec<String>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Target {
    #[prost(oneof = "TargetType", tags = "2, 3")]
    pub target_type: Option<TargetType>,
    #[prost(bytes = "vec", tag = "4")]
    pub resume_token: Vec<u8>,
    #[prost(int32, tag = "5")]
    pub target_id: i32,
}

#[derive(Clone, PartialEq, prost::Oneof)]
pub enum TargetType {
    #[prost(message, tag = "2")]
    Query(QueryTarget),
    #[prost(message, tag = "3")]
    Documents(DocumentsTarget),
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct ListenRequest {
    #[prost(string, tag = "1")]
    pub database: String,
    #[prost(oneof = "TargetEdit", tags = "2, 3")]
    pub target_change: Option<TargetEdit>,
}

#[derive(Clone, PartialEq, prost::Oneof)]
pub enum TargetEdit {
    #[prost(message, tag = "2")]
    Add(Target),
    #[prost(int32, tag = "3")]
    Remove(i32),
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct ListenResponse {
    #[prost(oneof = "Change", tags = "2, 3, 4, 5, 6")]
    pub change: Option<Change>,
}

#[derive(Clone, PartialEq, prost::Oneof)]
pub enum Change {
    #[prost(message, tag = "2")]
    Target(TargetChange),
    #[prost(message, tag = "3")]
    Document(DocumentChange),
    #[prost(message, tag = "4")]
    Delete(DocumentGone),
    #[prost(message, tag = "5")]
    Filter(ExistenceFilter),
    #[prost(message, tag = "6")]
    Remove(DocumentRemoved),
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct Status {
    #[prost(int32, tag = "1")]
    pub code: i32,
    #[prost(string, tag = "2")]
    pub message: String,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, prost::Enumeration)]
#[repr(i32)]
pub enum ChangeType {
    NoChange = 0,
    Add = 1,
    Remove = 2,
    Current = 3,
    Reset = 4,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct TargetChange {
    #[prost(enumeration = "ChangeType", tag = "1")]
    pub target_change_type: i32,
    #[prost(int32, repeated, tag = "2")]
    pub target_ids: Vec<i32>,
    #[prost(message, optional, tag = "3")]
    pub cause: Option<Status>,
    #[prost(bytes = "vec", tag = "4")]
    pub resume_token: Vec<u8>,
    #[prost(message, optional, tag = "6")]
    pub read_time: Option<Timestamp>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct DocumentChange {
    #[prost(message, optional, tag = "1")]
    pub document: Option<Document>,
    #[prost(int32, repeated, tag = "5")]
    pub target_ids: Vec<i32>,
    #[prost(int32, repeated, tag = "6")]
    pub removed_target_ids: Vec<i32>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct DocumentGone {
    #[prost(string, tag = "1")]
    pub document: String,
    #[prost(int32, repeated, tag = "6")]
    pub removed_target_ids: Vec<i32>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct DocumentRemoved {
    #[prost(string, tag = "1")]
    pub document: String,
    #[prost(int32, repeated, tag = "2")]
    pub removed_target_ids: Vec<i32>,
}

#[derive(Clone, PartialEq, prost::Message)]
pub struct ExistenceFilter {
    #[prost(int32, tag = "1")]
    pub target_id: i32,
    #[prost(int32, tag = "2")]
    pub count: i32,
}
