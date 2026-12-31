//! One picture of the screen, small enough to send. Made only when a parent asked, or for an app
//! the child is told is watched.

use jpeg_encoder::{ColorType, Encoder};
use windows::Win32::Foundation::{HWND, RECT};
use windows::Win32::Graphics::Dwm::{DWMWA_EXTENDED_FRAME_BOUNDS, DwmGetWindowAttribute};
use windows::Win32::Graphics::Gdi::{
    BI_RGB, BITMAPINFO, BITMAPINFOHEADER, BitBlt, CreateCompatibleBitmap, CreateCompatibleDC, DIB_RGB_COLORS, DeleteDC,
    DeleteObject, GetDC, GetDIBits, HALFTONE, HBITMAP, HDC, ReleaseDC, SRCCOPY, SelectObject, SetStretchBltMode,
    StretchBlt,
};
use windows::Win32::UI::HiDpi::{DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2, SetThreadDpiAwarenessContext};
use windows::Win32::UI::WindowsAndMessaging::{
    GetSystemMetrics, SM_CXVIRTUALSCREEN, SM_CYVIRTUALSCREEN, SM_XVIRTUALSCREEN, SM_YVIRTUALSCREEN,
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Shot {
    Jpeg(Vec<u8>),
    /// Nothing but black: the app on screen doesn't let itself be pictured.
    Hidden,
}

const QUALITIES: [u8; 3] = [72, 55, 38];
/// A pixel darker than this in every colour counts as black.
const NEARLY_BLACK: u8 = 4;

struct Screen(HDC);
impl Drop for Screen {
    fn drop(&mut self) {
        unsafe { ReleaseDC(None::<HWND>, self.0) };
    }
}
struct Memory(HDC, HBITMAP);
impl Drop for Memory {
    fn drop(&mut self) {
        let _ = unsafe { DeleteDC(self.0) };
        let _ = unsafe { DeleteObject(self.1.into()) };
    }
}

/// A window as it stands on the screen, or all monitors: at most [widest] pixels wide and [most] bytes.
pub fn grab(window: Option<isize>, widest: i32, most: usize) -> Option<Shot> {
    let (pixels, width, height) = pixels(window, widest)?;
    if pixels
        .as_chunks::<4>()
        .0
        .iter()
        .all(|p| p[..3].iter().all(|c| *c < NEARLY_BLACK))
    {
        return Some(Shot::Hidden);
    }
    QUALITIES.into_iter().find_map(|quality| {
        let mut out = Vec::new();
        Encoder::new(&mut out, quality)
            .encode(&pixels, width as u16, height as u16, ColorType::Bgra)
            .ok()?;
        (out.len() <= most).then_some(Shot::Jpeg(out))
    })
}

fn pixels(window: Option<isize>, widest: i32) -> Option<(Vec<u8>, i32, i32)> {
    unsafe {
        // Real pixels, whatever the display is scaled to.
        SetThreadDpiAwarenessContext(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2);
        let [x, y, w, h] = [
            SM_XVIRTUALSCREEN,
            SM_YVIRTUALSCREEN,
            SM_CXVIRTUALSCREEN,
            SM_CYVIRTUALSCREEN,
        ]
        .map(|m| GetSystemMetrics(m));
        let (x, y, w, h) = match window {
            None => (x, y, w, h),
            Some(window) => {
                let mut r = RECT::default();
                let (bounds, size) = ((&raw mut r).cast(), size_of::<RECT>() as u32);
                let window = HWND(window as *mut _);
                DwmGetWindowAttribute(window, DWMWA_EXTENDED_FRAME_BOUNDS, bounds, size).ok()?;
                // Only the part that is on a monitor.
                let (left, top) = (r.left.max(x), r.top.max(y));
                (left, top, r.right.min(x + w) - left, r.bottom.min(y + h) - top)
            }
        };
        if w <= 0 || h <= 0 {
            return None;
        }
        let screen = Screen(GetDC(None));
        let (width, height) = if w > widest {
            (widest, (h * widest / w).max(1))
        } else {
            (w, h)
        };
        let memory = Memory(
            CreateCompatibleDC(Some(screen.0)),
            CreateCompatibleBitmap(screen.0, width, height),
        );
        if screen.0.is_invalid() || memory.0.is_invalid() || memory.1.is_invalid() {
            return None;
        }
        let before = SelectObject(memory.0, memory.1.into());
        let copied = if (width, height) == (w, h) {
            BitBlt(memory.0, 0, 0, w, h, Some(screen.0), x, y, SRCCOPY).is_ok()
        } else {
            SetStretchBltMode(memory.0, HALFTONE);
            StretchBlt(memory.0, 0, 0, width, height, Some(screen.0), x, y, w, h, SRCCOPY).as_bool()
        };
        SelectObject(memory.0, before);
        copied
            .then(|| read(memory.0, memory.1, width, height))
            .flatten()
            .map(|p| (p, width, height))
    }
}

/// The bitmap's pixels as blue, green, red and alpha, from the top down.
pub(crate) fn read(dc: HDC, bitmap: HBITMAP, width: i32, height: i32) -> Option<Vec<u8>> {
    let mut info = BITMAPINFO {
        bmiHeader: BITMAPINFOHEADER {
            biSize: size_of::<BITMAPINFOHEADER>() as u32,
            biWidth: width,
            biHeight: -height,
            biPlanes: 1,
            biBitCount: 32,
            biCompression: BI_RGB.0,
            ..Default::default()
        },
        ..Default::default()
    };
    let mut out = vec![0u8; width as usize * height as usize * 4];
    let into = Some(out.as_mut_ptr().cast());
    let rows = unsafe { GetDIBits(dc, bitmap, 0, height as u32, into, &mut info, DIB_RGB_COLORS) };
    (rows == height).then_some(out)
}
