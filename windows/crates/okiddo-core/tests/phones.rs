//! Opens what the phones' own code sealed (`WindowsVectorsTest.kt` writes and checks the file).

use okiddo_core::crypto::{Identity, Ring, fingerprint, open_slot, unb64};
use std::collections::HashMap;

#[test]
fn data_sealed_by_a_phone_opens_here() {
    let file: HashMap<&str, &str> = include_str!("phone_vectors.txt")
        .lines()
        .filter_map(|l| l.split_once('='))
        .collect();
    let bytes = |name: &str| unb64(file[name]).unwrap();
    let child = Identity::from_pkcs8(&bytes("childPrivate")).unwrap();
    let parent = Identity::from_pkcs8(&bytes("parentPrivate")).unwrap();
    assert_eq!(child.public(), bytes("childPublic"));
    assert_eq!(parent.public(), bytes("parentPublic"));
    assert_eq!(fingerprint(child.public()), file["childFingerprint"]);

    // Either side of the pair makes the same key.
    let ring = parent.unwrap_from(child.public(), &bytes("wrapped")).unwrap();
    assert_eq!(ring, bytes("ring"));
    assert_eq!(child.unwrap_from(parent.public(), &bytes("wrapped")).unwrap(), ring);

    let ring = Ring::decode(&ring).unwrap();
    let text = open_slot(ring.keys(), &bytes("sealed"), "child-1", "usage/2026-12-31").unwrap();
    assert_eq!(
        String::from_utf8(text).unwrap(),
        "{\"win.game\":42,\"win.\u{644}\u{639}\u{628}\u{629}\":7}"
    );
}
