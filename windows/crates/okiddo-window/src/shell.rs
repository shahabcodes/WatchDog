//! The window, the tray icon, and who hears what.

use crate::look::Look;
use crate::notice::{Teller, chime, hush, ring, words};
use crate::pages::{RULES, file};
use crate::pipe;
use okiddo_windows::front::Watcher;
use okiddo_windows::power::screen_is_filled;
use serde_json::{Value, json};
use std::borrow::Cow;
use std::path::Path;
use std::time::Duration;
use tao::dpi::LogicalSize;
use tao::event::{Event as Happening, WindowEvent};
use tao::event_loop::{EventLoopProxy, EventLoopWindowTarget};
use tao::platform::windows::IconExtWindows;
use tao::window::{Icon, Window, WindowBuilder};
use tokio::sync::mpsc::UnboundedSender;
use tray_icon::menu::{Menu, MenuEvent, MenuItem};
use tray_icon::{MouseButton, MouseButtonState, TrayIcon, TrayIconBuilder, TrayIconEvent};
use wry::http::Response;
use wry::{
    MemoryUsageLevel, NewWindowResponse, ScrollBarStyle, WebContext, WebView, WebViewBuilder, WebViewBuilderExtWindows,
    WebViewExtWindows,
};

const PICTURE: &[u8] = include_bytes!("../ui/okiddo.png");
const SIZE: (f64, f64) = (460.0, 860.0);
const LEAST: (f64, f64) = (380.0, 480.0);
/// A closed window keeps its pages this long, so that opening it again is instant.
const KEEP_PAGES: Duration = Duration::from_secs(60);
const SNOOZE: Duration = Duration::from_secs(5 * 60);
/// A ring that nobody answers stops by itself.
const LONGEST_RING: Duration = Duration::from_secs(2 * 60);
/// A game takes a moment to fill the screen after it came to the front.
const LOOK_AGAIN: Duration = Duration::from_secs(3);
const HERE: &str = "http://okiddo.localhost/";

pub enum Event {
    /// A line from the program that keeps the rules.
    Heard(String),
    Linked(bool),
    /// A line from the page.
    Page(String),
    Open,
    /// Another program came to the front.
    Front,
    Later(After),
}

pub enum After {
    LetGo(u32),
    RingAgain(Value),
    RingEnds(u32),
    LookAgain,
}

struct Open {
    // Dropped in this order: the page before the window it is in.
    page: WebView,
    window: Window,
    /// The page has said it is there.
    ready: bool,
}

pub struct Shell {
    look: Look,
    teller: Teller,
    /// None in a hidden build: no tray icon, so nothing to right-click and quit.
    _tray: Option<TrayIcon>,
    _watcher: Option<Watcher>,
    context: WebContext,
    proxy: EventLoopProxy<Event>,
    out: UnboundedSender<String>,
    open: Option<Open>,
    shown: bool,
    linked: bool,
    state: Value,
    icons: Value,
    /// What the page opens with: a closed app or a ring.
    show: Option<Value>,
    ringing: Option<Value>,
    /// The window came up by itself, so it goes away by itself.
    by_itself: bool,
    /// Counts showing and hiding, and rings: a wait that began before the last one means nothing.
    turn: u32,
    rings: u32,
}

fn tray_icon() -> Option<tray_icon::Icon> {
    // The program's own icon, put in by build.rs.
    tray_icon::Icon::from_resource(1, None).ok()
}

/// A hidden build shows no tray icon; by default it does.
const HIDDEN: bool = option_env!("OKIDDO_HIDDEN").is_some();

impl Shell {
    pub fn new(folder: &Path, pipe: &str, proxy: EventLoopProxy<Event>) -> Option<Self> {
        let look = Look::open(folder);
        let picture = folder.join("okiddo.png");
        let _ = std::fs::write(&picture, PICTURE);
        let tray = if HIDDEN {
            None
        } else {
            let menu = Menu::new();
            menu.append(&MenuItem::new(look.say("pc_open", &[]), true, None)).ok()?;
            let tray = TrayIconBuilder::new()
                .with_tooltip(look.say("app_name", &[]))
                .with_icon(tray_icon()?)
                .with_menu(Box::new(menu))
                .with_menu_on_left_click(false)
                .build()
                .ok()?;
            let clicks = proxy.clone();
            TrayIconEvent::set_event_handler(Some(move |e| {
                if let TrayIconEvent::Click {
                    button: MouseButton::Left,
                    button_state: MouseButtonState::Up,
                    ..
                } = e
                {
                    let _ = clicks.send_event(Event::Open);
                }
            }));
            let chosen = proxy.clone();
            MenuEvent::set_event_handler(Some(std::sync::Arc::new(move |_| drop(chosen.send_event(Event::Open)))));
            Some(tray)
        };
        let (lines, links, fronts) = (proxy.clone(), proxy.clone(), proxy.clone());
        let out = pipe::stay(
            pipe.into(),
            move |line| drop(lines.send_event(Event::Heard(line))),
            move |on| drop(links.send_event(Event::Linked(on))),
        )
        .ok()?;
        Some(Self {
            teller: Teller::new(&look.say("app_name", &[]), &picture),
            context: WebContext::new(Some(folder.join("pages"))),
            look,
            _tray: tray,
            _watcher: Watcher::start(move || drop(fronts.send_event(Event::Front))),
            proxy,
            out,
            open: None,
            shown: false,
            linked: false,
            state: Value::Null,
            icons: Value::Null,
            show: None,
            ringing: None,
            by_itself: false,
            turn: 0,
            rings: 0,
        })
    }

    pub fn on(&mut self, event: Happening<Event>, target: &EventLoopWindowTarget<Event>) {
        match event {
            Happening::UserEvent(e) => self.hear(e, target),
            Happening::WindowEvent {
                event: WindowEvent::CloseRequested,
                ..
            } => self.hide(),
            _ => {}
        }
    }

    fn hear(&mut self, event: Event, target: &EventLoopWindowTarget<Event>) {
        match event {
            Event::Heard(line) => {
                let Ok(mut v) = serde_json::from_str::<Value>(&line) else {
                    return;
                };
                if v.get("news").is_some() {
                    self.news(v["news"].take(), target);
                    return;
                }
                self.tell(&v);
                for (name, kept) in [("state", &mut self.state), ("icons", &mut self.icons)] {
                    if let Some(new) = v.get_mut(name) {
                        *kept = new.take();
                    }
                }
            }
            Event::Linked(on) => {
                self.linked = on;
                self.tell(&json!({"linked": on}));
            }
            Event::Page(line) => self.page_says(&line),
            Event::Open => {
                // A ring that was waiting for the game to end is answered here.
                self.show = self.ringing.clone().or(self.show.take());
                self.by_itself = false;
                self.show(target);
            }
            Event::Front => {
                self.make_room(target);
                self.after(LOOK_AGAIN, After::LookAgain);
            }
            Event::Later(After::LookAgain) => self.make_room(target),
            Event::Later(After::LetGo(turn)) if turn == self.turn && !self.shown => self.open = None,
            Event::Later(After::RingEnds(ring)) if ring == self.rings && self.ringing.is_some() => {
                self.stop_ringing();
            }
            Event::Later(After::RingAgain(n)) => self.news(n, target),
            Event::Later(_) => {}
        }
    }

    fn after(&self, wait: Duration, what: After) {
        let proxy = self.proxy.clone();
        std::thread::spawn(move || {
            std::thread::sleep(wait);
            let _ = proxy.send_event(Event::Later(what));
        });
    }

    /// While a game fills the screen there are no pages in memory; when it is gone, a waiting ring shows.
    fn make_room(&mut self, target: &EventLoopWindowTarget<Event>) {
        if screen_is_filled() {
            if !self.shown {
                self.open = None;
            }
        } else if self.ringing.is_some() && !self.shown {
            self.show(target);
        }
    }

    fn news(&mut self, n: Value, target: &EventLoopWindowTarget<Event>) {
        if n["kind"] == "ring" {
            if n["on"] == true {
                self.rings += 1;
                self.after(LONGEST_RING, After::RingEnds(self.rings));
                self.ringing = Some(n.clone());
                ring();
            } else {
                if self.ringing.is_some() {
                    self.stop_ringing();
                }
                return;
            }
        } else if n["kind"] == "closed" {
            self.show = Some(n);
            self.by_itself |= !self.shown;
            self.show(target);
            return;
        }
        if let Some(said) = words(&self.look, &n) {
            let proxy = self.proxy.clone();
            let _ = self.teller.show(&said, move || drop(proxy.send_event(Event::Open)));
            if ["left", "answer", "joining", "close_apps"]
                .iter()
                .any(|k| n["kind"] == *k)
            {
                chime();
            }
        }
        if n["kind"] == "ring" && !screen_is_filled() {
            self.show = Some(n);
            self.by_itself |= !self.shown;
            self.show(target);
        }
    }

    fn stop_ringing(&mut self) {
        hush();
        self.ringing = None;
        self.show = None;
        self.tell(&json!({"show": {"kind": "ring", "on": false}}));
        if self.by_itself {
            self.hide();
        }
    }

    fn page_says(&mut self, line: &str) {
        let Ok(v) = serde_json::from_str::<Value>(line) else {
            return;
        };
        let Some(own) = v["win"].as_str() else {
            let _ = self.out.send(line.into());
            return;
        };
        match own {
            "ready" => {
                if let Some(open) = &mut self.open {
                    open.ready = true;
                }
                let show = self.show.take();
                self.tell(&json!({"prefs": self.look.to_json(), "linked": self.linked, "icons": self.icons, "state": self.state}));
                if let Some(show) = show {
                    self.tell(&json!({"show": show}));
                }
            }
            "prefs" => {
                self.look.set(&v["prefs"]);
                self.tell(&json!({"prefs": self.look.to_json()}));
            }
            "quiet" => {
                hush();
                self.ringing = None;
            }
            "later" => {
                hush();
                if let Some(n) = self.ringing.take() {
                    self.after(SNOOZE, After::RingAgain(n));
                }
                self.hide();
            }
            "done" if self.by_itself => self.hide(),
            _ => {}
        }
    }

    /// Hands [v] to the page. JSON is always a value in JavaScript too.
    fn tell(&self, v: &Value) {
        if let Some(open) = self.open.as_ref().filter(|o| o.ready) {
            let _ = open.page.evaluate_script(&format!("got({v})"));
        }
    }

    fn show(&mut self, target: &EventLoopWindowTarget<Event>) {
        if self.open.is_none() {
            self.open = self.make(target);
        } else if let Some(show) = self.show.take_if(|_| self.open.as_ref().is_some_and(|o| o.ready)) {
            self.tell(&json!({"show": show}));
        } else if !self.shown {
            self.tell(&json!({"home": true}));
        }
        let Some(open) = &self.open else { return };
        self.turn += 1;
        self.shown = true;
        let _ = open.page.set_visible(true);
        let _ = open.page.set_memory_usage_level(MemoryUsageLevel::Normal);
        open.window.set_visible(true);
        open.window.set_minimized(false);
        open.window.set_focus();
        let _ = open.page.focus();
    }

    fn hide(&mut self) {
        self.shown = false;
        self.by_itself = false;
        let Some(open) = &self.open else { return };
        open.window.set_visible(false);
        let _ = open.page.set_visible(false);
        let _ = open.page.set_memory_usage_level(MemoryUsageLevel::Low);
        self.tell(&json!({"home": true}));
        self.turn += 1;
        self.after(KEEP_PAGES, After::LetGo(self.turn));
    }

    fn make(&mut self, target: &EventLoopWindowTarget<Event>) -> Option<Open> {
        let screen = target
            .primary_monitor()
            .map(|m| m.size().to_logical::<f64>(m.scale_factor()));
        // The taskbar and the title bar need their place too.
        let height = screen.map_or(SIZE.1, |s| SIZE.1.min(s.height - 100.0).max(LEAST.1));
        let window = WindowBuilder::new()
            .with_title(self.look.say("app_name", &[]))
            .with_inner_size(LogicalSize::new(SIZE.0, height))
            .with_min_inner_size(LogicalSize::new(LEAST.0, LEAST.1))
            .with_window_icon(Icon::from_resource(1, None).ok())
            .with_visible(false)
            .with_theme(Some(if self.look.dark() {
                tao::window::Theme::Dark
            } else {
                tao::window::Theme::Light
            }))
            .build(target)
            .ok()?;
        let paper = if self.look.dark() {
            (0x0E, 0x17, 0x30, 255)
        } else {
            (0xF5, 0xF8, 0xFD, 255)
        };
        let from_page = self.proxy.clone();
        let page = WebViewBuilder::new_with_web_context(&mut self.context)
            .with_custom_protocol("okiddo".into(), |_, asked| {
                let found = file(asked.uri().path());
                let (kind, body) = found.unwrap_or(("text/plain", b""));
                Response::builder()
                    .status(if found.is_some() { 200 } else { 404 })
                    .header("Content-Type", kind)
                    .header("Content-Security-Policy", RULES)
                    .body(Cow::Borrowed(body))
                    .unwrap_or_default()
            })
            .with_ipc_handler(move |asked| {
                if asked.uri().to_string().starts_with(HERE) {
                    let _ = from_page.send_event(Event::Page(asked.into_body()));
                }
            })
            .with_navigation_handler(|to| to == HERE)
            .with_new_window_req_handler(|_, _| NewWindowResponse::Deny)
            .with_download_started_handler(|_, _| false)
            .with_background_color(paper)
            .with_browser_accelerator_keys(false)
            .with_scroll_bar_style(ScrollBarStyle::FluentOverlay)
            .with_default_context_menus(false)
            .with_general_autofill_enabled(false)
            .with_hotkeys_zoom(false)
            .with_devtools(false)
            .with_url(HERE)
            .build(&window)
            .ok()?;
        Some(Open {
            page,
            window,
            ready: false,
        })
    }
}
