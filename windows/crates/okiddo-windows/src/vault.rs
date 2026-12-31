//! Files only this Windows account on this PC can open (Windows' data protection).

use std::io;
use std::path::{Path, PathBuf};
use windows::Win32::Foundation::{HLOCAL, LocalFree};
use windows::Win32::Security::Cryptography::{
    CRYPT_INTEGER_BLOB, CRYPTPROTECT_UI_FORBIDDEN, CryptProtectData, CryptUnprotectData,
};

fn blob(bytes: &[u8]) -> CRYPT_INTEGER_BLOB {
    CRYPT_INTEGER_BLOB {
        cbData: bytes.len() as u32,
        pbData: bytes.as_ptr().cast_mut(),
    }
}

fn take(out: CRYPT_INTEGER_BLOB) -> Vec<u8> {
    let bytes = unsafe { std::slice::from_raw_parts(out.pbData, out.cbData as usize) }.to_vec();
    let _ = unsafe { LocalFree(Some(HLOCAL(out.pbData.cast()))) };
    bytes
}

pub fn protect(plain: &[u8]) -> io::Result<Vec<u8>> {
    let mut out = CRYPT_INTEGER_BLOB::default();
    unsafe {
        CryptProtectData(
            &blob(plain),
            None,
            None,
            None,
            None,
            CRYPTPROTECT_UI_FORBIDDEN,
            &mut out,
        )
    }?;
    Ok(take(out))
}

pub fn unprotect(sealed: &[u8]) -> io::Result<Vec<u8>> {
    let mut out = CRYPT_INTEGER_BLOB::default();
    unsafe {
        CryptUnprotectData(
            &blob(sealed),
            None,
            None,
            None,
            None,
            CRYPTPROTECT_UI_FORBIDDEN,
            &mut out,
        )
    }?;
    Ok(take(out))
}

/// None when there is no such file yet.
pub fn load(file: &Path) -> io::Result<Option<Vec<u8>>> {
    match std::fs::read(file) {
        Ok(sealed) => unprotect(&sealed).map(Some),
        Err(e) if e.kind() == io::ErrorKind::NotFound => Ok(None),
        Err(e) => Err(e),
    }
}

/// Written beside and then swapped in, so a power cut leaves the old file or the new one.
pub fn save(file: &Path, plain: &[u8]) -> io::Result<()> {
    let sealed = protect(plain)?;
    if let Some(folder) = file.parent() {
        std::fs::create_dir_all(folder)?;
    }
    let new = PathBuf::from(format!("{}.new", file.display()));
    let mut out = std::fs::File::create(&new)?;
    io::Write::write_all(&mut out, &sealed)?;
    out.sync_all()?;
    drop(out);
    std::fs::rename(&new, file)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_saved_file_opens_again_and_shows_nothing() {
        let file = std::env::temp_dir().join(format!("okiddo-vault-{}.bin", std::process::id()));
        assert!(load(&file).unwrap().is_none());
        save(&file, b"the ring").unwrap();
        save(&file, b"the newer ring").unwrap();
        assert_eq!(load(&file).unwrap().unwrap(), b"the newer ring");
        assert!(
            !std::fs::read(&file)
                .unwrap()
                .windows(8)
                .any(|w| w == b"the ring" || w == b"the newe")
        );
        std::fs::remove_file(&file).unwrap();
    }
}
