//! The programs on this PC, as the Start menu lists them, and their icons.

use crate::program::{app_id, described, far};
use crate::screen::read;
use std::path::{Path, PathBuf};
use windows::Win32::Foundation::SIZE;
use windows::Win32::Graphics::Gdi::{CreateCompatibleDC, DeleteDC, DeleteObject};
use windows::Win32::System::Com::{
    CLSCTX_INPROC_SERVER, COINIT_APARTMENTTHREADED, CoCreateInstance, CoInitializeEx, IPersistFile, STGM_READ,
};
use windows::Win32::UI::Shell::{
    IShellItemImageFactory, IShellLinkW, SHCreateItemFromParsingName, SIIGBF_ICONONLY, ShellLink,
};
use windows::core::{HSTRING, Interface};

const ICON: i32 = 48;
/// Start menu folders are not deeper than this in practice.
const DEEPEST: u32 = 5;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Installed {
    pub app: String,
    pub label: String,
    pub path: PathBuf,
}

/// Must be called once on a thread before the rest.
pub fn prepare_thread() {
    let _ = unsafe { CoInitializeEx(None, COINIT_APARTMENTTHREADED) };
}

/// The Start menu of everyone, and of the person whose roaming folder is [roaming].
pub fn start_menus(roaming: Option<PathBuf>) -> Vec<PathBuf> {
    let everyone = std::env::var_os("ProgramData").map(PathBuf::from);
    [everyone, roaming]
        .into_iter()
        .flatten()
        .map(|f| f.join("Microsoft\\Windows\\Start Menu\\Programs"))
        .collect()
}

pub fn installed(folders: &[PathBuf]) -> Vec<Installed> {
    let mut links = Vec::new();
    folders.iter().for_each(|f| find_links(f, DEEPEST, &mut links));
    let mut out: Vec<Installed> = links.iter().filter_map(|l| behind(l)).collect();
    out.sort_by(|a, b| a.app.cmp(&b.app));
    out.dedup_by(|a, b| a.app == b.app);
    out
}

fn find_links(folder: &Path, deeper: u32, out: &mut Vec<PathBuf>) {
    for entry in std::fs::read_dir(folder).into_iter().flatten().flatten() {
        let path = entry.path();
        if path.is_dir() {
            if deeper > 0 {
                find_links(&path, deeper - 1, out);
            }
        } else if path.extension().is_some_and(|e| e.eq_ignore_ascii_case("lnk")) {
            out.push(path);
        }
    }
}

fn behind(link: &Path) -> Option<Installed> {
    let mut target = [0u16; 1024];
    unsafe {
        let shell: IShellLinkW = CoCreateInstance(&ShellLink, None, CLSCTX_INPROC_SERVER).ok()?;
        shell
            .cast::<IPersistFile>()
            .ok()?
            .Load(&HSTRING::from(link), STGM_READ)
            .ok()?;
        shell.GetPath(&mut target, std::ptr::null_mut(), 0).ok()?;
    }
    let len = target.iter().position(|c| *c == 0)?;
    let path = PathBuf::from(String::from_utf16_lossy(&target[..len]));
    if far(&path) {
        return None;
    }
    let app = app_id(&path);
    let is_program = path.extension().is_some_and(|e| e.eq_ignore_ascii_case("exe")) && path.is_file();
    let leaves = ["unins", "setup", "install", "update", "crashpad"]
        .iter()
        .any(|w| app.contains(w));
    let label = described(&path).unwrap_or_else(|| link.file_stem().unwrap_or_default().to_string_lossy().into());
    (is_program && !leaves).then_some(Installed { app, label, path })
}

/// The program's icon as a small PNG.
pub fn icon(path: &Path) -> Option<Vec<u8>> {
    if far(path) {
        return None;
    }
    unsafe {
        let item: IShellItemImageFactory = SHCreateItemFromParsingName(&HSTRING::from(path), None).ok()?;
        let bitmap = item.GetImage(SIZE { cx: ICON, cy: ICON }, SIIGBF_ICONONLY).ok()?;
        let dc = CreateCompatibleDC(None);
        let pixels = read(dc, bitmap, ICON, ICON);
        let _ = DeleteDC(dc);
        let _ = DeleteObject(bitmap.into());
        png(pixels?)
    }
}

fn png(mut pixels: Vec<u8>) -> Option<Vec<u8>> {
    for p in pixels.as_chunks_mut::<4>().0 {
        let [b, g, r, a] = *p;
        // Windows gives colours already multiplied by how solid they are.
        let full = |c: u8| {
            if a == 0 {
                0
            } else {
                (u32::from(c) * 255 / u32::from(a)).min(255) as u8
            }
        };
        *p = [full(r), full(g), full(b), a];
    }
    let mut out = Vec::new();
    let mut encoder = png::Encoder::new(&mut out, ICON as u32, ICON as u32);
    encoder.set_color(png::ColorType::Rgba);
    encoder.set_depth(png::BitDepth::Eight);
    encoder.write_header().ok()?.write_image_data(&pixels).ok()?;
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn it_finds_programs_with_icons() {
        prepare_thread();
        let apps = installed(&start_menus(std::env::var_os("APPDATA").map(Into::into)));
        assert!(!apps.is_empty());
        assert!(apps.iter().all(|a| a.app.starts_with("win.") && !a.label.is_empty()));
        assert!(
            apps.iter()
                .any(|a| icon(&a.path).is_some_and(|i| i.starts_with(b"\x89PNG")))
        );
    }
}
