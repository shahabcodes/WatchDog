// What is open here, what a click does, and the way to the program.
let s = null, icons = {}, prefs = { lang: "auto", look: "auto", size: "1", version: "" }, dark = false;
const ui = { tab: "home", pages: [], menu: false, sheet: "", span: "today", askFor: 15, askApp: "", later: [], busy: false };
const $ = (id) => document.getElementById(id);
const calls = new Map();
let calling = 0, fresh = true, codeTimer = 0;

const post = (v) => window.ipc?.postMessage(JSON.stringify(v));
/** Asks the program for something. Its answer, or an error with `why`. */
const call = (v) => new Promise((ok, no) => {
  const n = ++calling;
  calls.set(n, { ok, no });
  post({ ...v, n });
  setTimeout(() => { if (calls.delete(n)) no(Error("offline")); }, 20000);
});

/** Changes [old] into [now] in place, so focus, scrolling and running movement stay as they are. */
function patch(old, now) {
  if (old.nodeType !== now.nodeType || old.nodeName !== now.nodeName) return old.replaceWith(now);
  if (old.nodeType === 3) { if (old.data !== now.data) old.data = now.data; return; }
  for (const { name } of [...old.attributes]) if (!now.hasAttribute(name)) old.removeAttribute(name);
  for (const { name, value } of now.attributes) if (old.getAttribute(name) !== value) old.setAttribute(name, value);
  if (old.nodeName === "INPUT") { if (old !== document.activeElement) old.value = now.value; return; }
  const [a, b] = [[...old.childNodes], [...now.childNodes]];
  b.forEach((n, i) => (a[i] ? patch(a[i], n) : old.append(n)));
  a.slice(b.length).forEach((n) => n.remove());
}
function put(el, html, key) {
  if (el.html === html) return;
  const same = el.key === key;
  el.html = html; el.key = key;
  if (!same) { el.innerHTML = html; return; }
  const next = document.createElement(el.nodeName);
  next.innerHTML = html;
  const kept = [...next.childNodes], have = [...el.childNodes];
  kept.forEach((n, i) => (have[i] ? patch(have[i], n) : el.append(n)));
  have.slice(kept.length).forEach((n) => n.remove());
}

function draw() {
  lang = prefs.lang === "auto" ? (navigator.language.startsWith("ar") ? "ar" : "en") : prefs.lang;
  dark = prefs.look === "auto" ? matchMedia("(prefers-color-scheme: dark)").matches : prefs.look === "dark";
  const root = document.documentElement;
  root.lang = lang; root.dir = lang === "ar" ? "rtl" : "ltr"; root.className = dark ? "dark" : ""; root.style.setProperty("--size", prefs.size);
  const ready = s?.loaded;
  const name = ui.pages.at(-1), key = !ready ? "loading" : !s.supervised ? (s.name ? "pairing" : "naming") : name || ui.tab;
  let html;
  if (key === "loading") html = loading();
  else if (key === "naming") html = naming(s);
  else if (key === "pairing") html = pairing(s);
  else if (name) html = `<div class="full push">${PAGES[name](s)}</div>${menu()}`;
  else html = `<div class="scroll ${ui.tab === "home" ? "" : "washed"}">${TABS[ui.tab](s)}</div>${menu()}`;
  const page = $("page"), changed = page.key !== key + lang;
  put(page, html, key + lang);
  // The shell is fully pinned; the root must never scroll (a focus jump can nudge it and push a page's top bar off screen).
  if (document.scrollingElement?.scrollTop) document.scrollingElement.scrollTop = 0;
  if (changed) { page.classList.add("fresh"); setTimeout(() => page.classList.remove("fresh"), 600); }
  let over = "", overKey = "";
  if (ui.ring && ready) [over, overKey] = [ringPage(s), "ring"];
  else if (ready && questions(s)) [over, overKey] = [questions(s), "question"];
  else if (ui.closed && ready) [over, overKey] = [closedPage(s), "closed" + ui.closed.at];
  else if (ui.sheet && ready && s.supervised) [over, overKey] = [SHEETS[ui.sheet](s), "sheet" + ui.sheet];
  const top = $("over"), opened = overKey && top.key !== overKey;
  put(top, over, overKey);
  page.inert = !!over;
  if (opened) top.querySelector("[role*=dialog] button, .sheet button")?.focus({ preventScroll: true, focusVisible: false });
  if (key === "pairing" || name === "secure") getCode(); else stopCode();
  if (key === "me" && ui.parents === undefined && !ui.askingParents) getParents();
}

function say(text) {
  const n = $("note");
  n.textContent = text; n.classList.add("on");
  clearTimeout(n.timer); n.timer = setTimeout(() => n.classList.remove("on"), 3600);
}
/** Does [work] once, with the buttons off, and says what went wrong. */
async function busy(work) {
  if (ui.busy) return;
  ui.busy = true; draw();
  try { await work(); } catch (e) { say(t(e.why === "offline" || e.message === "offline" ? "ke_no_internet" : "ky_that_didnt_go_through")); }
  ui.busy = false; draw();
}

function getCode() {
  if (codeTimer) return;
  codeTimer = 1;
  call({ do: "code" }).then((c) => { ui.code = c; ui.codeWhy = ""; return Math.max(5000, c.expires - Date.now() - 5000); }, () => { ui.codeWhy = "x"; return 10000; })
    .then((wait) => { if (codeTimer) { codeTimer = setTimeout(() => { codeTimer = 0; draw(); }, wait); draw(); } });
}
function stopCode() { if (codeTimer) { clearTimeout(codeTimer); codeTimer = 0; ui.code = null; } }
function getParents() {
  ui.askingParents = true;
  call({ do: "parents" }).then((r) => { ui.parents = r?.parents ?? []; }, () => { ui.parents = null; }).then(() => { ui.askingParents = false; draw(); });
}

const appOf = (id) => s.apps.find((a) => a.app === id);
const ask = (kind, app, name, minutes = 0) => busy(async () => { await call({ do: "ask", kind, app: app || "", label: name || "", minutes }); if (ui.sheet) { ui.sheet = ""; say(t("kx_asked_your_parent")); } });
const newDraft = (kind) => ({ kind, limit: 60, watch: 60, hours: "open_hours", school: "", days: [1, 2, 3, 4, 5, 6, 7], start: kind === "quiet" ? 1260 : 960, end: kind === "quiet" ? 420 : 1080 });
const setting = (name) => (d) => { prefs[name] = d.to; post({ win: "prefs", prefs: { lang: prefs.lang, look: prefs.look, size: prefs.size } }); };

const ACTS = {
  menu: () => { ui.menu = !ui.menu; },
  tab: (d) => { ui.tab = d.to; ui.menu = false; ui.pages = []; if (d.to === "me") ui.parents = undefined; },
  span: (d) => { ui.span = d.to; },
  back: () => { if (ui.pages.at(-1) === "own" && ui.draft) ui.draft = null; else ui.pages.pop(); },
  close: () => { ui.sheet = ""; },
  rules: () => { ui.pages.push("rules"); }, picture: () => { ui.pages.push("picture"); }, settings: () => { ui.pages.push("settings"); }, secure: () => { ui.pages.push("secure"); },
  own: () => { ui.draft = null; ui.query = ""; ui.pages.push("own"); },
  own_kind: (d, kind) => { ui.draft = newDraft(kind); },
  own_app: (d, app) => { ui.draft.app = app; ui.draft.label = s.installed.find(([a]) => a === app)?.[1] ?? app; },
  own_other: () => { ui.draft.app = ""; },
  own_hours: (d) => { ui.draft.hours = d.to; }, own_school: (d) => { ui.draft.school = d.to; }, own_watch: (d, n) => { ui.draft.watch = +n; },
  step: (d) => { ui.draft[d.to] = (ui.draft[d.to] + +d.by + 1440) % 1440; },
  day: (d) => { const n = +d.to, all = ui.draft.days; ui.draft.days = all.includes(n) ? all.filter((x) => x !== n) : [...all, n].sort(); },
  own_add: () => { ui.sheet = "confirm"; },
  own_yes: () => busy(async () => {
    const d = ui.draft, l = draftLock(d);
    await call({ do: "own_rule", kind: l.kind, app: d.app || "", label: d.label || "", limit: d.limit, watch: d.watch, start: d.start, end: l.window.end, days: d.days, school: !!d.school });
    ui.sheet = ""; ui.draft = null; ui.pages.pop();
    say(t(d.kind === "quiet" ? "kt_added_to_your_rest_times" : "kt_added_only_your_parent"));
  }),
  character: (d) => { s.character = d.to; call({ do: "look", character: d.to }).catch(() => say(t("ke_no_internet"))); },
  colour: (d) => { s.colour = d.to; call({ do: "look", colour: d.to }).catch(() => say(t("ke_no_internet"))); },
  name: () => busy(async () => { const name = ui.name.trim(); await call({ do: "look", name }); s.name = name; }),
  app: (d) => { ui.app = d.app; ui.sheet = "app"; },
  message: () => { ui.sheet = "message"; }, help: () => { ui.sheet = "help"; },
  say: (d) => busy(async () => { await call({ do: "message", kind: d.to }); ui.sheet = ""; say(t(d.to === "HELP" ? "msg_help_sent" : "msg_sent")); }),
  ask: (d, kind) => { const a = appOf(ui.app); return ask(kind, a.app, a.label); },
  ask_time: () => { const a = ui.sheet === "app" ? appOf(ui.app) : shown(s).find((x) => usedUp(x, s)); ui.askApp = a && limited(a) ? a.app : ""; ui.askFor = 15; ui.sheet = "ask"; },
  ask_for: (d) => { ui.askFor = +d.to; }, ask_app: (d) => { ui.askApp = d.to; },
  ask_send: () => ask("MORE_TIME", ui.askApp, appOf(ui.askApp)?.label, ui.askFor),
  stay_up: () => ask("EXTEND_BEDTIME", "", "", 15),
  cancel: (d) => busy(async () => { await call({ do: "cancel_ask", id: d.id }); if (ui.sheet) { ui.sheet = ""; } say(t("ky_ask_cancelled")); }),
  answer: (d) => {
    if (d.to === "key" && !d.yes) { ui.later.push(d.id); return; }
    ui.answerWhy = "";
    return busy(async () => {
      try { await call(d.to === "key" ? { do: "key", key: d.id } : { do: d.to, id: d.id, approve: !!d.yes }); if (d.to === "key") ui.later.push(d.id); } catch (e) { ui.answerWhy = t("k_couldnt_answer_try_again"); }
    });
  },
  closed_ask: (d, kind) => ask(kind, ui.closed.app, ui.closed.label, kind === "MORE_TIME" || kind === "EXTEND_BEDTIME" ? 15 : 0),
  closed_done: () => { ui.closed = null; post({ win: "done" }); },
  ring_ok: () => { ui.ring.ok = true; post({ win: "quiet" }); call({ do: "stop_ring" }).catch(() => {}); },
  ring_later: () => { ui.ring = null; post({ win: "later" }); }, ring_done: () => { ui.ring = null; post({ win: "done" }); },
  set_lang: setting("lang"), set_look: setting("look"), set_size: setting("size"),
};

document.addEventListener("click", (e) => {
  const el = e.target.closest("[data-do]");
  if (!el || el.disabled) return;
  const i = el.dataset.do.indexOf(":"), act = i < 0 ? el.dataset.do : el.dataset.do.slice(0, i);
  ACTS[act](el.dataset, i < 0 ? "" : el.dataset.do.slice(i + 1));
  draw();
});
document.addEventListener("input", (e) => {
  if (e.target.id === "query") ui.query = e.target.value;
  if (e.target.id === "name") ui.name = e.target.value;
  if (e.target.id === "limit") ui.draft.limit = +e.target.value;
  draw();
});
document.addEventListener("keydown", (e) => {
  if (e.key === "Enter" && e.target.id === "name" && ui.name?.trim()) { ACTS.name(); return; }
  if (e.key !== "Escape") return;
  if (ui.ring) return;
  if (ui.sheet) ui.sheet = ""; else if (ui.menu) ui.menu = false; else if (ui.pages.length) ACTS.back(); else { if (ui.closed) ui.closed = null; post({ win: "done" }); }
  draw();
});
document.addEventListener("contextmenu", (e) => e.preventDefault());
matchMedia("(prefers-color-scheme: dark)").addEventListener("change", draw);

/** Every line from the program comes in here. */
function got(v) {
  if (v.prefs) prefs = v.prefs;
  if ("linked" in v) ui.linked = v.linked;
  if (v.icons) icons = v.icons;
  if (v.state) {
    s = v.state;
    if (ui.closed) {
      const yes = s.asks.find((r) => r.status === "APPROVED" && r.answeredAt > ui.closed.at && (r.app === ui.closed.app || r.kind === "EXTEND_BEDTIME"));
      if (yes && !ui.closed.yes) { ui.closed.yes = true; const at = ui.closed.at; setTimeout(() => { if (ui.closed?.at === at) ACTS.closed_done(); draw(); }, 1500); }
    }
  }
  if (v.show) { ui.closed = v.show.kind === "closed" ? { ...v.show, at: Date.now() } : ui.closed; if (v.show.kind === "ring") ui.ring = v.show.on ? { message: v.show.message } : ui.ring?.ok ? ui.ring : null; }
  if (v.reply) { const c = calls.get(v.reply); calls.delete(v.reply); if (c) v.ok ? c.ok(v.value) : c.no(Object.assign(Error(v.why), { why: v.why })); }
  if (v.home) { ui.closed = null; ui.sheet = ""; ui.menu = false; ui.pages = []; ui.tab = "home"; ui.parents = undefined; }
  if (!v.reply) draw();
}
draw();
post({ win: "ready" });
