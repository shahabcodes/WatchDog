// Words, times and small pieces of a page. MADE (made.js) holds the phone app's own wording and icons.
let lang = "en";

const t = (key, ...args) => {
  const text = MADE.words[lang][key] ?? MADE.words.en[key];
  if (text === undefined) throw Error("no words for " + key);
  return args.reduce((s, a, i) => s.replaceAll(`%${i + 1}$s`, () => a), text);
};
const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const ic = (name, cls = "", size = 24) =>
  `<svg class="${cls}" width="${size}" height="${size}" viewBox="0 0 24 24" aria-hidden="true">${MADE.icons[name]}</svg>`;
const box = (name, hue) => `<span class="box ${hue}">${ic(name)}</span>`;

const dur = (m) => {
  const h = Math.floor(m / 60), r = m % 60;
  return h && r ? t("ui_dur_h_m", h, r) : h ? t("ui_dur_h", h) : t("ui_dur_m", r);
};
const longDur = (m) => {
  const h = Math.floor(m / 60), r = m % 60;
  return !h ? t("kv_dur_min", r) : r ? t("kv_dur_h_min", h, r) : t("kv_dur_h", h);
};
/** "9 PM", "9:30 PM" for a minute of the day. */
const clock = (minute) => {
  const h = Math.floor(minute / 60) % 24, m = minute % 60;
  return `${h % 12 || 12}${m ? ":" + String(m).padStart(2, "0") : ""} ${t(h < 12 ? "kx_time_am" : "kx_time_pm")}`;
};
const clockOf = (millis) => { const d = new Date(millis); return clock(d.getHours() * 60 + d.getMinutes()); };
const list = (items) => items.reduce((a, b) => t("kx_x_comma_x", a, b));
/** ISO day 1 to 7. 1 January 2024 was a Monday. */
const dayName = (day, width) => new Intl.DateTimeFormat(lang, { weekday: width }).format(new Date(2024, 0, day));
const daysText = (days) => {
  const key = [...days].sort().join("");
  if (key === "1234567") return t("k_every_day");
  if (key === "12345") return t("k_weekdays");
  if (key === "67") return t("k_weekends");
  return key ? list([...key].map((d) => dayName(+d, "short"))) : t("kx_no_days");
};
const hoursText = (w) => {
  const all = w.days.length === 7;
  return all ? t("kt_x_to_x", clock(w.start), clock(w.end)) : t("kv_x_to_x_days", clock(w.start), clock(w.end), daysText(w.days).toLowerCase());
};
const restText = (w) =>
  !w.on ? t("kv_off") : w.allDay ? daysText(w.days) : t("kv_x_to_x_days", clock(w.start), clock(w.end), daysText(w.days).toLowerCase());
const upper = (s) => s.charAt(0).toLocaleUpperCase(lang) + s.slice(1);
const ago = (at, now) => {
  const m = Math.max(0, Math.floor((now - at) / 60000));
  if (m < 1) return t("kv_sent_just_now");
  if (m < 60) return t("kv_sent_x_min_ago", m);
  return m < 1440 ? t("kv_sent_x_h_ago", Math.floor(m / 60)) : t("kv_sent_x_d_ago", Math.floor(m / 1440));
};
const often = (s) =>
  s >= 300 ? t("k_about_every_x_minutes", Math.floor(s / 60)) : s >= 60 ? t("k_about_once_a_minute") : t("k_about_x_times_a_minute", Math.floor(60 / s));

/** The same letters always give the same number. */
const hash = (s) => [...String(s)].reduce((h, c) => (h * 31 + c.charCodeAt(0)) >>> 0, 7);
const LETTER_COLOURS = ["#2F7BFF", "#E8513B", "#0C8F72", "#6A54E8", "#C77700", "#C22A6B"];
const icon = (app, label) =>
  icons[app]
    ? `<span class="icon"><img src="data:image/png;base64,${esc(icons[app])}" alt=""></span>`
    : `<span class="icon" style="background:${LETTER_COLOURS[hash(app) % 6]}">${esc((label || "?").charAt(0).toLocaleUpperCase())}</span>`;

const row = (lead, title, sub, act = "") =>
  `<${act ? `button data-do="${act}"` : "div"} class="row${act ? " tap" : ""}">${lead}<span class="grow"><b>${esc(title)}</b>${sub ? `<span class="sub" style="display:block">${esc(sub)}</span>` : ""}</span>${act ? ic("Next", "turn muted", 18) : ""}</${act ? "button" : "div"}>`;
const leaf = (name, hue, title, sub, act) =>
  `<button class="leaf tap" data-do="${act}">${box(name, hue)}<span><b>${esc(title)}</b>${sub ? `<span class="sub" style="display:block">${esc(sub)}</span>` : ""}</span></button>`;
const note = (name, hue, text) => `<div class="note"><span style="color:var(--${hue})">${ic(name, "", 26)}</span><span class="grow">${esc(text)}</span></div>`;
const label = (text, extra = "") => `<div class="label" role="heading" aria-level="2"><span>${esc(text)}</span>${extra}</div>`;
const button = (text, act, kind = "", name = "", off = false) =>
  `<button class="btn tap ${kind}" data-do="${act}" ${off ? "disabled" : ""}>${name ? ic(name, "turn", 21) : ""}<span>${esc(text)}</span></button>`;

const KIDS = ["LEO", "EMMA", "OMAR", "SARA", "NOAH", "LINA", "ZAYD", "MIA"];
const PICKED_FROM = ["LEO", "EMMA", "NOAH", "MIA", "OMAR", "OMAR_NOGLASS", "OMAR_SWEEP", "LINA", "ZAYD", "SARA"];
const COLOURS = {
  BLUE: ["#DCEBFF", "#A9D0FF", "#1B5BE0", "#1F3F86", "#17306A", "#2F7BFF"],
  CORAL: ["#FFE9E1", "#FFC3B5", "#C93A28", "#7A2B2B", "#5E2028", "#FF6B57"],
  GREEN: ["#DDF8EE", "#9CE5CB", "#0A7F5E", "#155C4C", "#10463F", "#19B98A"],
  VIOLET: ["#EFEBFF", "#CDC2FF", "#5B45DB", "#41358F", "#30286F", "#7F69F2"],
  YELLOW: ["#FFF4D3", "#FFDD8C", "#8F6200", "#6A5218", "#503E16", "#E09A12"],
  PINK: ["#FFE7F1", "#FFBFD9", "#C22A6B", "#7A2A52", "#5E2042", "#F0568F"],
};
const childPicture = (s) => `ok_char_${(PICKED_FROM.includes(s.character) ? s.character : KIDS[hash(s.name) % KIDS.length]).toLowerCase()}.webp`;
const childColour = (s) => (COLOURS[s.colour] ? s.colour : Object.keys(COLOURS)[hash(s.name + "c") % 6]);
const childFill = (s) => { const c = COLOURS[childColour(s)]; return dark ? `linear-gradient(${c[3]},${c[4]})` : `linear-gradient(${c[0]},${c[1]})`; };
const parentPicture = (id) => `ok_grownup_${["nadia", "dad", "grandpa"][hash(id) % 3]}.webp`;
