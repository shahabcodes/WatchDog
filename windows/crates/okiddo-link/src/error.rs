/// What went wrong with the server. Nothing in here holds a token or anything the child typed.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LinkError {
    /// No internet, or the server didn't answer: try again later.
    Offline(String),
    /// The sign-in is no longer valid.
    SignedOut,
    /// The security rules said no.
    Refused(String),
    NotFound,
    /// A function said why, in words for the person using it.
    Said {
        reason: String,
        message: String,
    },
    Other(String),
}

impl std::fmt::Display for LinkError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Offline(why) => write!(f, "offline: {why}"),
            Self::SignedOut => f.write_str("signed out"),
            Self::Refused(why) => write!(f, "refused: {why}"),
            Self::NotFound => f.write_str("not found"),
            Self::Said { reason, message } => write!(f, "{message} ({reason})"),
            Self::Other(why) => f.write_str(why),
        }
    }
}

impl std::error::Error for LinkError {}

impl From<tonic::Status> for LinkError {
    fn from(s: tonic::Status) -> Self {
        use tonic::Code;
        match s.code() {
            Code::Unauthenticated => Self::SignedOut,
            Code::PermissionDenied => Self::Refused(s.message().to_string()),
            Code::NotFound => Self::NotFound,
            Code::Unavailable | Code::DeadlineExceeded | Code::Cancelled | Code::Unknown | Code::Aborted => {
                Self::Offline(s.message().to_string())
            }
            _ => Self::Other(format!("{:?}: {}", s.code(), s.message())),
        }
    }
}

impl From<reqwest::Error> for LinkError {
    fn from(e: reqwest::Error) -> Self {
        // The address can carry the API key, so it is left out.
        Self::Offline(e.without_url().to_string())
    }
}
