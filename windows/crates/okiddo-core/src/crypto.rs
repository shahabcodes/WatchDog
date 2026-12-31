//! The phones' end-to-end encryption (`E2ee.kt`, `Aead.kt`, `Hkdf.kt`, `RingCodec`), byte for byte.
//!
//! A sealed blob is `iv(12) || ciphertext || tag(16)`, AES-256-GCM. The data keys are wrapped for
//! each parent with a key made from ECDH on P-256 and HKDF-SHA256.

use aes_gcm::aead::{Aead, Payload};
use aes_gcm::{Aes256Gcm, KeyInit};
use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use hkdf::Hkdf;
use p256::pkcs8::{DecodePrivateKey, DecodePublicKey, EncodePrivateKey, EncodePublicKey};
use p256::{PublicKey, SecretKey};
use sha2::{Digest, Sha256};
use zeroize::Zeroizing;

const IV_LEN: usize = 12;
const KEY_LEN: usize = 32;
const KEK_INFO: &[u8] = b"watch-dog/e2ee/kek/v1";
const FINGERPRINT_BYTES: usize = 8;
/// The ring's encoding counts its keys in one byte; the phones stop at 64.
pub const MAX_RING: usize = 64;

pub type DataKey = [u8; KEY_LEN];

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CryptoError {
    /// Not the right key, the wrong place, or changed on the way.
    Refused,
    /// Not a key or a blob at all.
    Malformed,
    /// Windows gave no random bytes.
    NoRandom,
}

impl std::fmt::Display for CryptoError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(match self {
            Self::Refused => "the data did not open with this key",
            Self::Malformed => "not a valid key or sealed blob",
            Self::NoRandom => "no random bytes available",
        })
    }
}

impl std::error::Error for CryptoError {}

fn random<const N: usize>() -> Result<[u8; N], CryptoError> {
    let mut out = [0u8; N];
    getrandom::fill(&mut out).map_err(|_| CryptoError::NoRandom)?;
    Ok(out)
}

pub fn new_data_key() -> Result<DataKey, CryptoError> {
    random()
}

pub fn seal(key: &DataKey, plain: &[u8], aad: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let iv: [u8; IV_LEN] = random()?;
    let cipher = Aes256Gcm::new(key.into());
    let sealed = cipher
        .encrypt((&iv).into(), Payload { msg: plain, aad })
        .map_err(|_| CryptoError::Malformed)?;
    Ok([iv.as_slice(), &sealed].concat())
}

pub fn open(key: &DataKey, blob: &[u8], aad: &[u8]) -> Result<Vec<u8>, CryptoError> {
    let (iv, sealed) = blob.split_first_chunk::<IV_LEN>().ok_or(CryptoError::Malformed)?;
    let cipher = Aes256Gcm::new(key.into());
    cipher
        .decrypt(iv.into(), Payload { msg: sealed, aad })
        .map_err(|_| CryptoError::Refused)
}

pub fn sha256(bytes: &[u8]) -> [u8; 32] {
    Sha256::digest(bytes).into()
}

pub fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

/// The short name of a public key or a ring: the first 8 bytes of its SHA-256.
pub fn fingerprint(bytes: &[u8]) -> String {
    hex(&sha256(bytes)[..FINGERPRINT_BYTES])
}

pub fn b64(bytes: &[u8]) -> String {
    STANDARD.encode(bytes)
}

pub fn unb64(text: &str) -> Result<Vec<u8>, CryptoError> {
    STANDARD.decode(text.trim()).map_err(|_| CryptoError::Malformed)
}

/// Data bound to its child only, as older versions wrote it.
pub fn child_aad(child: &str) -> Vec<u8> {
    child.as_bytes().to_vec()
}

/// Data bound to its child and the document it is in, so it can't be moved to another.
pub fn slot_aad(child: &str, slot: &str) -> Vec<u8> {
    format!("{child}|{slot}").into_bytes()
}

/// Opens [blob] with any key of the ring, trying the bindings in the order the phones do.
pub fn open_slot(ring: &[DataKey], blob: &[u8], child: &str, slot: &str) -> Option<Vec<u8>> {
    [slot_aad(child, slot), child_aad(child), Vec::new()]
        .iter()
        .find_map(|aad| ring.iter().find_map(|key| open(key, blob, aad).ok()))
}

/// This device's long-lived P-256 key pair. The private half never leaves the PC.
pub struct Identity {
    secret: SecretKey,
    public: Vec<u8>,
}

impl Identity {
    pub fn new() -> Result<Self, CryptoError> {
        loop {
            // A random number can fall outside the curve's range; that is about one in 2^32.
            let bytes = Zeroizing::new(random::<KEY_LEN>()?);
            if let Ok(secret) = SecretKey::from_slice(bytes.as_slice()) {
                return Self::from_secret(secret);
            }
        }
    }

    pub fn from_pkcs8(der: &[u8]) -> Result<Self, CryptoError> {
        Self::from_secret(SecretKey::from_pkcs8_der(der).map_err(|_| CryptoError::Malformed)?)
    }

    fn from_secret(secret: SecretKey) -> Result<Self, CryptoError> {
        let der = secret
            .public_key()
            .to_public_key_der()
            .map_err(|_| CryptoError::Malformed)?;
        Ok(Self {
            public: der.as_bytes().to_vec(),
            secret,
        })
    }

    pub fn to_pkcs8(&self) -> Result<Zeroizing<Vec<u8>>, CryptoError> {
        let der = self.secret.to_pkcs8_der().map_err(|_| CryptoError::Malformed)?;
        Ok(Zeroizing::new(der.as_bytes().to_vec()))
    }

    /// The public key as X.509 SubjectPublicKeyInfo, the form the phones publish.
    pub fn public(&self) -> &[u8] {
        &self.public
    }

    fn kek(&self, peer: &[u8]) -> Result<Zeroizing<DataKey>, CryptoError> {
        let peer_key = PublicKey::from_public_key_der(peer).map_err(|_| CryptoError::Malformed)?;
        let shared = p256::ecdh::diffie_hellman(self.secret.to_nonzero_scalar(), peer_key.as_affine());
        let (first, second) = if self.public() <= peer {
            (self.public(), peer)
        } else {
            (peer, self.public())
        };
        let salt = sha256(&[first, second].concat());
        let mut kek = Zeroizing::new([0u8; KEY_LEN]);
        Hkdf::<Sha256>::new(Some(&salt), shared.raw_secret_bytes())
            .expand(KEK_INFO, kek.as_mut_slice())
            .map_err(|_| CryptoError::Malformed)?;
        Ok(kek)
    }

    /// Seals [secret] so that only the holder of [peer]'s private key can open it.
    pub fn wrap_for(&self, peer: &[u8], secret: &[u8]) -> Result<Vec<u8>, CryptoError> {
        seal(&*self.kek(peer)?, secret, &[])
    }

    pub fn unwrap_from(&self, peer: &[u8], wrapped: &[u8]) -> Result<Vec<u8>, CryptoError> {
        open(&*self.kek(peer)?, wrapped, &[])
    }
}

/// The child's data keys, newest first. The first one seals; any of them opens.
#[derive(Clone, PartialEq, Eq)]
pub struct Ring(Vec<DataKey>);

impl Ring {
    pub fn new() -> Result<Self, CryptoError> {
        Ok(Self(vec![new_data_key()?]))
    }

    pub fn keys(&self) -> &[DataKey] {
        &self.0
    }

    pub fn newest(&self) -> &DataKey {
        &self.0[0]
    }

    /// A new key in front, so whoever held the old ones can't read what comes next.
    pub fn rotate(&mut self) -> Result<(), CryptoError> {
        self.0.insert(0, new_data_key()?);
        self.0.truncate(MAX_RING);
        Ok(())
    }

    /// One count byte, then the keys.
    pub fn encode(&self) -> Zeroizing<Vec<u8>> {
        let mut out = Zeroizing::new(vec![self.0.len() as u8]);
        self.0.iter().for_each(|k| out.extend_from_slice(k));
        out
    }

    pub fn decode(bytes: &[u8]) -> Result<Self, CryptoError> {
        // A single bare key is how the first versions kept it.
        if let Ok(only) = <DataKey>::try_from(bytes) {
            return Ok(Self(vec![only]));
        }
        let (&count, rest) = bytes.split_first().ok_or(CryptoError::Malformed)?;
        if count == 0 || rest.len() != usize::from(count) * KEY_LEN {
            return Err(CryptoError::Malformed);
        }
        Ok(Self(
            rest.chunks_exact(KEY_LEN).filter_map(|k| k.try_into().ok()).collect(),
        ))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_blob_opens_only_with_its_key_and_place() {
        let key = new_data_key().unwrap();
        let blob = seal(&key, b"where", b"child-1").unwrap();
        assert_eq!(blob.len(), 12 + 5 + 16);
        assert_eq!(open(&key, &blob, b"child-1").unwrap(), b"where");
        assert_eq!(open(&key, &blob, b"child-2"), Err(CryptoError::Refused));
        assert_eq!(
            open(&new_data_key().unwrap(), &blob, b"child-1"),
            Err(CryptoError::Refused)
        );
        let mut changed = blob.clone();
        *changed.last_mut().unwrap() ^= 1;
        assert_eq!(open(&key, &changed, b"child-1"), Err(CryptoError::Refused));
        assert_eq!(open(&key, &[0; 5], b""), Err(CryptoError::Malformed));
    }

    #[test]
    fn wrapped_keys_open_only_for_the_pair() {
        let (child, parent, stranger) = (
            Identity::new().unwrap(),
            Identity::new().unwrap(),
            Identity::new().unwrap(),
        );
        let ring = Ring::new().unwrap();
        let wrapped = child.wrap_for(parent.public(), &ring.encode()).unwrap();
        assert_eq!(parent.unwrap_from(child.public(), &wrapped).unwrap(), *ring.encode());
        assert!(stranger.unwrap_from(child.public(), &wrapped).is_err());
    }

    #[test]
    fn an_identity_survives_being_saved() {
        let id = Identity::new().unwrap();
        let again = Identity::from_pkcs8(&id.to_pkcs8().unwrap()).unwrap();
        assert_eq!(id.public(), again.public());
    }

    #[test]
    fn the_ring_keeps_old_keys_behind_a_new_one() {
        let mut ring = Ring::new().unwrap();
        let old = *ring.newest();
        ring.rotate().unwrap();
        assert_ne!(ring.newest(), &old);
        assert_eq!(ring.keys()[1], old);
        assert!(Ring::decode(&ring.encode()).unwrap() == ring);
        assert!(Ring::decode(&[]).is_err());
        assert!(Ring::decode(&[2, 0, 0]).is_err());
        assert_eq!(Ring::decode(&old).unwrap().keys(), &[old]);
    }

    #[test]
    fn older_bindings_still_open() {
        let ring = [new_data_key().unwrap()];
        for aad in [slot_aad("c", "usage/1"), child_aad("c"), vec![]] {
            let blob = seal(&ring[0], b"x", &aad).unwrap();
            assert_eq!(
                open_slot(&ring, &blob, "c", "usage/1").as_deref(),
                Some(b"x".as_slice())
            );
        }
        let elsewhere = seal(&ring[0], b"x", &slot_aad("c", "usage/2")).unwrap();
        assert_eq!(open_slot(&ring, &elsewhere, "c", "usage/1"), None);
    }

    #[test]
    fn the_fingerprint_is_the_phones() {
        assert_eq!(fingerprint(b"abc"), "ba7816bf8f01cfea");
    }
}
