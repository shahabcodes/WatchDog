//! Puts the icon and names into the program, and, for the setup file, the programs it installs:
//! OKIDDO_FILES names the folder that holds them.

use std::path::Path;

fn main() -> std::io::Result<()> {
    // Setup runs from a downloads folder with a parent's rights: no library is taken from beside it.
    println!("cargo:rustc-link-arg-bins=/DEPENDENTLOADFLAG:0x800");
    println!("cargo:rerun-if-env-changed=OKIDDO_FILES");
    println!("cargo:rerun-if-env-changed=OKIDDO_HIDDEN");
    let mut list = String::from("pub const FILES: &[(&str, &[u8])] = &[");
    if let Some(folder) = std::env::var_os("OKIDDO_FILES") {
        for name in ["okiddo-agent.exe", "okiddo-kids.exe", "okiddo-guard.exe"] {
            let file = Path::new(&folder).join(name);
            println!("cargo:rerun-if-changed={}", file.display());
            list += &format!("({name:?}, include_bytes!({:?})),", file.display().to_string());
        }
    }
    let out = std::env::var_os("OUT_DIR").ok_or_else(|| std::io::Error::other("no OUT_DIR"))?;
    std::fs::write(Path::new(&out).join("files.rs"), list + "];")?;
    let mut about = winresource::WindowsResource::new();
    about
        .set_icon_with_id("../okiddo-window/ui/okiddo.ico", "1")
        .set("ProductName", "Okiddo Kids")
        .set("FileDescription", "Okiddo Kids")
        .set_manifest_file("okiddo-guard.manifest");
    about.compile()
}
