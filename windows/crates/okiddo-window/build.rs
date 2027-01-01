//! Puts the icon, the names and the manifest into the program.

fn main() -> std::io::Result<()> {
    println!("cargo:rerun-if-changed=ui");
    println!("cargo:rerun-if-env-changed=OKIDDO_HIDDEN");
    let mut about = winresource::WindowsResource::new();
    about
        .set_icon_with_id("ui/okiddo.ico", "1")
        .set("ProductName", "Okiddo Kids")
        .set("FileDescription", "Okiddo Kids")
        .set_manifest_file("okiddo-kids.manifest");
    about.compile()
}
