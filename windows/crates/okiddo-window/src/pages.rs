//! The pages, fonts and pictures, all inside the program. Nothing is loaded from the internet.

const FONTS: &str = "font/ttf";
const PICTURE: &str = "image/webp";

macro_rules! art {
    ($($name:literal),*) => {
        &[$((concat!($name, ".webp"), include_bytes!(concat!("../../../../core/ui/src/main/res/drawable-nodpi/", $name, ".webp")))),*]
    };
}

static ART: &[(&str, &[u8])] = art!(
    "ok_char_emma",
    "ok_char_leo",
    "ok_char_lina",
    "ok_char_mia",
    "ok_char_noah",
    "ok_char_omar",
    "ok_char_omar_noglass",
    "ok_char_omar_sweep",
    "ok_char_sara",
    "ok_char_zayd",
    "ok_grownup_dad",
    "ok_grownup_grandpa",
    "ok_grownup_nadia"
);

static FILES: &[(&str, &str, &[u8])] = &[
    ("", "text/html", include_bytes!("../ui/index.html")),
    ("style.css", "text/css", include_bytes!("../ui/style.css")),
    ("made.js", "text/javascript", MADE.as_bytes()),
    ("words.js", "text/javascript", include_bytes!("../ui/words.js")),
    ("pages.js", "text/javascript", include_bytes!("../ui/pages.js")),
    ("app.js", "text/javascript", include_bytes!("../ui/app.js")),
    (
        "figtree.ttf",
        FONTS,
        include_bytes!("../../../../core/ui/src/main/res/font/figtree.ttf"),
    ),
    (
        "noto_sans_arabic.ttf",
        FONTS,
        include_bytes!("../../../../core/ui/src/main/res/font/noto_sans_arabic.ttf"),
    ),
];

/// The phone app's wording, for the notices too.
pub const MADE: &str = include_str!("../ui/made.js");

/// Only what is in the program may be shown or run.
pub const RULES: &str = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; \
                         img-src 'self' data:; font-src 'self'";

/// The kind and bytes of the file at [path], as the page asks for it.
pub fn file(path: &str) -> Option<(&'static str, &'static [u8])> {
    let name = path.trim_start_matches('/');
    let one = FILES
        .iter()
        .find(|(n, ..)| *n == name)
        .map(|(_, kind, bytes)| (*kind, *bytes));
    one.or_else(|| ART.iter().find(|(n, _)| *n == name).map(|(_, bytes)| (PICTURE, *bytes)))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_file_a_page_names_is_there() {
        let text = |n: &str| String::from_utf8_lossy(file(n).unwrap().1).into_owned();
        let (page, style) = (text("/"), text("/style.css"));
        let named = page
            .split(['"', '\''])
            .filter(|w| w.ends_with(".js") || w.ends_with(".css"));
        let fonts = style.split("url(").skip(1).map(|w| w.split(')').next().unwrap());
        let mut found = 0;
        for name in named.chain(fonts) {
            assert!(file(name).is_some(), "{name}");
            found += 1;
        }
        assert_eq!(found, 7);
        assert!(file("/../Cargo.toml").is_none());
    }
}
