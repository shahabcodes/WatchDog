// Every page as a string of HTML, made from what the program says (`s`) and what is open here (`ui`).

const REST_WORDS = { closed: "k_closed", bedtime: "k_bedtime", school: "k_school", own_school: "k_school", quiet: "kv_quiet_time" };
const allowed = (a, s) => a.allowedUntil > s.now;
const leftOf = (a, s) => Math.max((a.rule?.limit ?? 0) - a.minutes, allowed(a, s) ? Math.ceil((a.allowedUntil - s.now) / 60000) : 0, 0);
const limited = (a) => a.rule?.limit != null && !a.rule.blocked;
const watched = (a) => a.rule?.watch > 0 && !a.rule.blocked;
const usedUp = (a, s) => limited(a) && !a.closedByHours && a.minutes >= a.rule.limit && !allowed(a, s);
const closedApp = (a, s) => !!s.rest || !!a.closed || usedUp(a, s);
const waiting = (s, kinds, app) => s.asks.find((r) => r.status === "PENDING" && kinds.includes(r.kind) && (app === undefined || r.app === app));
/** Real apps: Windows' own pieces have no name or time of their own to show. */
const shown = (s) => s.apps.filter((a) => a.minutes > 0 || a.rule || a.isNew);

function appLine(a, s, asking = false) {
  if (s.rest) return t(REST_WORDS[s.rest.kind]);
  if (allowed(a, s)) return t("kc_x_left", dur(leftOf(a, s)));
  if (a.rule?.blocked || a.isNew && a.closed) return t("k_closed");
  if (a.closedByHours) return t("kv_closed_now");
  if (!limited(a)) return t("k_open");
  return usedUp(a, s) ? t(asking ? "k_time_is_up" : "ks_all_used") : t("kc_x_left", dur(a.rule.limit - a.minutes));
}
const restUntil = (s) => (s.rest.kind === "closed" && s.rest.until ? clockOf(s.rest.until) : s.opensAt != null ? clock(s.opensAt) : "");

const appTile = (a, s) =>
  `<button class="app tap ${closedApp(a, s) ? "dim" : ""}" data-do="app" data-app="${esc(a.app)}">${icon(a.app, a.label)}${watched(a) ? `<span class="eye">${ic("Eye")}</span>` : ""}<b class="cut">${esc(a.label)}</b><span class="cut muted">${esc(appLine(a, s))}</span></button>`;

function playTime(s) {
  const some = shown(s).filter(limited);
  let head = t("k_you_can_play_for"), big, sub;
  if (s.rest) {
    head = t("kv_apps_are_closed");
    big = t(s.rest.kind === "closed" ? "k_closed" : REST_WORDS[s.rest.kind]);
    const until = restUntil(s);
    sub = [until && upper(t("kv_until_x", until)), s.rest.kind === "quiet" || s.rest.kind === "own_school" ? t("kv_you_set_this_one") : t("kv_time_saved_for_later")].filter(Boolean).join(" · ");
  } else if (!some.length) {
    head = t("k_screen_time_today"); big = dur(s.total); sub = t("k_no_daily_limits_on_your_apps");
  } else {
    const left = some.reduce((n, a) => n + leftOf(a, s), 0), bed = s.bedtime;
    const soon = bed.on && !bed.allDay && bed.days.includes(s.weekday) && bed.start > s.minute && bed.start - s.minute <= 720;
    big = dur(left);
    sub = !left ? t("kv_all_used_for_today") : soon ? t("kv_bedtime_is_at_x", clock(bed.start)) : t("kv_left_today");
  }
  return `<div class="play"><div class="head">${esc(head)}</div><div class="big ${s.rest || big.length > 7 ? "wide" : ""}">${esc(big)}</div><div class="sub">${esc(sub)}</div></div>`;
}

function askWords(r) {
  const app = r.label || t("kc_an_app");
  const words = {
    MORE_TIME: r.label ? ["k_for_x_more_minutes_of_x", r.minutes, app] : ["k_for_x_more_minutes", r.minutes],
    UNLOCK_APP: ["k_to_use_x", app], EXTEND_BEDTIME: ["k_to_stay_up_x_more_minutes", r.minutes], USE_IN_SCHOOL: ["k_to_use_x_in_school_time", app],
    SUPERVISED_ACCESS: ["k_to_use_x_while_your_parent_sees", app], LIFT_HOURS: ["k_to_use_x_at_any_time", app],
  }[r.kind];
  return words ? t(...words) : app;
}
const askCard = (r, s) =>
  `<div class="asked"><span class="dot"></span><span class="grow"><b>${esc(t("k_you_asked_x", askWords(r)))}</b><span class="sub">${esc(t("kz_x_they_can_say", ago(r.at, s.now)))}</span></span><button class="mini tap" data-do="cancel" data-id="${esc(r.id)}">${esc(t("k_cancel"))}</button></div>`;

function home(s) {
  const hour = Math.floor(s.minute / 60), night = s.rest?.kind === "bedtime" || hour >= 20 || hour < 5;
  const part = t(hour >= 5 && hour < 12 ? "k_good_morning" : hour >= 12 && hour < 17 ? "k_good_afternoon" : "k_good_evening");
  const pending = s.asks.find((r) => r.status === "PENDING");
  const denied = !pending && s.asks.filter((r) => r.status === "DENIED" && s.now - r.answeredAt < 3600000).sort((a, b) => b.answeredAt - a.answeredAt)[0];
  const apps = shown(s).sort((a, b) => limited(b) - limited(a) || b.minutes - a.minutes).slice(0, 8);
  const anyTime = shown(s).some(limited) || s.bedtime.on || s.school.on;
  let ask = "";
  if (!pending) {
    if (s.rest?.kind === "bedtime") ask = button(t("kw_ask_to_stay_up_x_minutes", 15), "stay_up", "", "Send");
    else if (!s.rest && anyTime) ask = button(t("k_ask_for_more_time"), "ask_time", "", "Plus");
  }
  return `<div class="hero ${night ? "night" : ""}"><h1>${esc(part)}${s.name ? (lang === "ar" ? "، " : ", ") + esc(s.name) : ""}</h1>
    <button class="figure tap" data-do="picture" aria-label="${esc(t("k_change_my_picture"))}"><img src="${childPicture(s)}" alt=""></button></div>
  <div class="sheetlike"><div class="grab"></div><div class="body">${playTime(s)}
    ${pending ? askCard(pending, s) : ""}
    ${denied ? `<div class="asked" style="background:var(--soft)">${box("Clock", "coral")}<span class="grow"><b>${esc(t("k_not_right_now"))}</b><span class="sub">${esc(t("kz_they_answered"))}</span></span></div>` : ""}
    ${ask}
    ${apps.length ? `<div>${label(t("k_my_apps"), `<button data-do="rules" style="font-size:15px;color:var(--accent);min-height:42px">${esc(t("k_all_my_rules"))}</button>`)}<div class="apps">${apps.map((a) => appTile(a, s)).join("")}</div></div>` : ""}
    <div class="pair"><button class="tile green tap" data-do="message">${ic("Chat")}<span><b>${esc(t("msg_title"))}</b><span class="sub">${esc(t("msg_tile_note"))}</span></span></button>
      <button class="tile coral tap" data-do="help">${ic("Heart")}<span><b>${esc(t("msg_help"))}</b><span class="sub">${esc(t("msg_help_tile_note"))}</span></span></button></div>
    <button class="stat green tap" data-do="tab" data-to="me">${box("Shield", "")}<span class="grow"><b>${esc(t("k_youre_protected"))}</b><span class="sub" style="display:block">${esc(t(s.online ? "k_connected_to_your_family" : "pc_no_internet"))}</span></span>${ic("Next", "turn muted", 18)}</button>
  </div></div>`;
}

const seg = (options, chosen, act) => {
  const at = options.findIndex(([v]) => v === chosen), n = options.length, way = document.documentElement.dir === "rtl" ? -1 : 1;
  return `<div class="seg" role="radiogroup"><i style="width:calc((100% - 8px)/${n});transform:translateX(${at * 100 * way}%)${way < 0 ? ";left:auto;right:4px" : ""}"></i>${options
    .map(([v, words]) => `<button role="radio" aria-checked="${v === chosen}" data-do="${act}" data-to="${v}">${esc(words)}</button>`).join("")}</div>`;
};

function today(s) {
  const used = s.apps.filter((a) => a.minutes > 0 || limited(a) || a.closed).sort((a, b) => b.minutes - a.minutes);
  const strong = ["#2F7BFF", "#19B98A", "#FF6B57", "#7F69F2", "#E09A12", "#F0568F", "#A9BBD6"];
  const line = (a) => {
    if (allowed(a, s)) return t("k_x_allowed_until_x", dur(a.minutes), clockOf(a.allowedUntil));
    if (a.closed && a.closed !== "limit") return t("k_closed");
    return !limited(a) ? "" : usedUp(a, s) ? t("kz_all_used_today") : t("kz_x_left_of_x", longDur(a.rule.limit - a.minutes), longDur(a.rule.limit));
  };
  const share = (a) => (limited(a) ? Math.min(100, (100 * a.minutes) / a.rule.limit) : (100 * a.minutes) / (used[0].minutes || 1));
  if (!used.length) return `<div class="empty">${box("Clock", "blue")}<b>${esc(t("kz_nothing_yet_today"))}</b><span class="muted">${esc(t("k_your_apps_show_up_here_as_you_use"))}</span></div>`;
  return `<div class="bigtime"><b>${esc(longDur(s.total))}</b><span class="muted">${esc(t("kz_so_far_today"))}</span></div>
    <div class="strip">${used.filter((a) => a.minutes).slice(0, 7).map((a, i) => `<i style="flex:${a.minutes};background:${strong[i]}"></i>`).join("")}</div>
    <div class="card">${used.map((a) => `<div class="row">${icon(a.app, a.label)}<span class="grow"><span class="over"><b class="cut">${esc(a.label)}</b><span>${esc(longDur(a.minutes))}</span></span><span class="bar" style="display:block"><i class="${limited(a) ? "" : "free"}" style="width:${share(a)}%"></i></span>${line(a) ? `<span class="sub">${esc(line(a))}</span>` : ""}</span></div>`).join("")}</div>`;
}

function week(s) {
  const days = [6, 5, 4, 3, 2, 1, 0].map((back) => {
    const d = new Date(`${s.day}T12:00:00`); d.setDate(d.getDate() - back);
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    return { day: d.getDay() || 7, minutes: back ? s.before[key] ?? null : s.total, now: !back };
  });
  const known = days.filter((d) => d.minutes !== null), sum = known.reduce((n, d) => n + d.minutes, 0);
  const most = Math.max(60, ...known.map((d) => d.minutes)), mean = Math.round(sum / known.length);
  return `<div class="bigtime"><b>${esc(longDur(sum))}</b><span class="muted">${esc(t("kz_this_week_small"))}</span></div>
    <div class="card" style="padding:18px 16px"><div class="week">${days.map((d) => `<div class="${d.now ? "now" : ""}" title="${esc(d.minutes === null ? "—" : longDur(d.minutes))}"><i style="height:${((d.minutes ?? 0) / most) * 104}px"></i>${esc(dayName(d.day, "short"))}</div>`).join("")}
    <hr style="bottom:${26 + (mean / most) * 104}px"><em style="bottom:${16 + (mean / most) * 104}px">${esc(dur(mean))}</em></div></div>`;
}

const restRows = (s) => {
  const own = (w, key, name, hue) => row(box(name, hue), t(key), restText(w));
  return row(box("Moon", "violet"), t("k_bedtime"), restText(s.bedtime)) + row(box("School", "blue"), t("k_school"), restText(s.school))
    + s.ownSchool.map((w) => own(w, "kv_school_yours", "School", "blue")).join("") + s.quiet.map((w) => own(w, "kv_quiet_time_yours", "Moon", "violet")).join("");
};

const time = (s) => `<div class="body"><h1 class="title">${esc(t("k_my_time"))}</h1>
  ${seg([["today", t("k_today")], ["week", t("k_last_7_days")]], ui.span, "span")}
  ${ui.span === "today" ? today(s) : week(s)}
  <div class="card">${label(t("kz_bedtime_and_school"))}${restRows(s)}</div></div>`;

function apps(s) {
  const all = shown(s).sort((a, b) => a.label.localeCompare(b.label)), shut = all.filter((a) => closedApp(a, s)), open = all.filter((a) => !closedApp(a, s));
  const group = (title, items) => (items.length ? `<div class="card group">${label(t(title))}<div class="apps">${items.map((a) => appTile(a, s)).join("")}</div></div>` : "");
  return `<div class="body"><h1 class="title">${esc(t("k_my_apps"))}</h1>
    ${all.length ? group("kz_open_now", open) + group("k_closed", shut) : `<div class="empty">${box("Grid", "blue")}<span class="muted">${esc(t("k_your_apps_show_up_here_as_you_use"))}</span></div>`}
    ${all.some(watched) ? note("Eye", "green", t("kz_eye_note")) : ""}
    <div class="pair">${leaf("Rules", "blue", t("k_all_my_rules"), t("kz_everything_they_set"), "rules")}${leaf("Plus", "green", t("kz_my_own_rule"), t("kz_only_stricter"), "own")}</div></div>`;
}

function me(s) {
  const parents = ui.parents;
  const people = parents === undefined ? `<div class="row muted">${esc(t("k_checking"))}</div>`
    : parents === null ? `<div class="row muted">${esc(t("pc_no_internet"))}</div>`
    : parents.map((p) => `<div class="row"><span class="icon" style="border-radius:50%;background:var(--chip)"><img src="${parentPicture(p.uid)}" alt=""></span><span class="grow"><b class="cut">${esc(p.email || t("k_a_parent_account_no_email"))}</b></span></div>`).join("");
  const see = (name, key, not = "") => `<div class="see ${not}"><span ${not ? "" : 'style="color:var(--green)"'}>${ic(name)}</span>${esc(t(key))}</div>`;
  return `<div class="body"><h1 class="title">${esc(t("k_me"))}</h1>
    <button class="mecard tap" data-do="picture" style="background:${childFill(s)}"><img src="${childPicture(s)}" alt=""><span><b>${esc(s.name || t("k_me"))}</b>${esc(t("k_change_my_picture"))}</span></button>
    <div class="card">${label(t("kz_supervised_by"))}${people}<p class="muted" style="padding:6px 0 12px">${esc(t("kz_they_look_after"))}</p></div>
    <div class="card">${label(t("kz_what_they_can_see"))}${see("Clock", "kz_which_apps_how_long")}${see("Screen", "kz_your_screen_when_they_ask")}${see("Eye", "k_apps_with_screenshots")}
      <hr>${see("Map", "pc_not_where_you_are", "not")}${see("Chat", "kz_not_your_messages", "not")}${see("Picture", "kz_not_your_photos", "not")}<p class="muted" style="padding:8px 0 12px">${esc(t("kz_screenshot_shows"))}</p></div>
    <div class="pair">${leaf("Rules", "blue", t("k_all_my_rules"), t("kz_set_for_this_phone"), "rules")}${leaf("Settings", "neutral", t("k_settings"), t("pc_look_language"), "settings")}</div></div>`;
}

const topBar = (title) => `<div class="top"><button data-do="back" aria-label="${esc(t("ui_back"))}">${ic("Back", "turn")}</button><h1 style="font-size:19px">${esc(title)}</h1></div>`;
const page = (title, body, foot = "") => `${topBar(title)}<div class="scroll under ${foot ? "foot" : ""}"><div class="body">${body}</div></div>${foot ? `<div class="foot-bar">${foot}</div>` : ""}`;

function ruleWords(a) {
  const r = a.rule;
  if (!r) return t("kx_newly_installed_apps_stay_blocked");
  if (r.blocked) return t("k_closed");
  const parts = [];
  if (r.watch > 0) parts.push(t("kt_screenshots_x", often(r.watch)));
  if (r.limit != null) parts.push(t("kt_x_a_day", longDur(r.limit)));
  if (r.schedule.length) parts.push(t(r.scheduleBlocks ? "kt_closed_x" : "kt_open_x", list(r.schedule.map(hoursText))));
  r.ownOpen.forEach((w) => parts.push(t("kt_open_x", hoursText(w))));
  if (r.ownClosed.length) parts.push(t("kt_closed_x", list(r.ownClosed.map(hoursText))));
  return parts.length ? upper(list(parts)) : t("k_open");
}

const LOCK_LOOK = { block: ["Lock", "coral"], limit: ["Clock", "blue"], closed_hours: ["Clock", "yellow"], open_hours: ["Clock", "green"], watch: ["Eye", "green"], quiet: ["Moon", "violet"], other: ["Lock", "neutral"] };
function lockWords(l) {
  if (l.kind === "block") return [t("kx_x_colon_x", l.label, t("k_closed").toLowerCase()), t("kt_it_stays_closed_all_day")];
  if (l.kind === "limit") return [t("kx_x_colon_x", l.label, t("kt_x_a_day", longDur(l.minutes))), t("kx_if_your_parent_set_a_shorter_limit")];
  if (l.kind === "closed_hours") return [t("kx_x_colon_x", l.label, t("kt_set_hours").toLowerCase()), upper(t("kt_closed_x", hoursText(l.window)))];
  if (l.kind === "open_hours") return [t("kx_x_colon_x", l.label, t("kt_set_hours").toLowerCase()), upper(t("kt_open_x", hoursText(l.window)))];
  if (l.kind === "watch") return [t("kx_x_colon_x", l.label, t("kt_screenshots").toLowerCase()), upper(t("kt_screenshots_x", often(l.minutes)))];
  if (l.kind === "quiet") return [t(l.school ? "kv_school_yours" : "kv_quiet_time_yours"), restText({ on: true, ...l.window })];
  return [l.label || t("kx_added_on_this_phone"), ""];
}

function rules(s) {
  const ruled = shown(s).filter((a) => a.rule && ruleWords(a) !== t("k_open") || a.isNew).sort((a, b) => a.label.localeCompare(b.label));
  const locks = s.locks.map((l) => { const [title, line] = lockWords(l); return row(box(...LOCK_LOOK[l.kind]), title, line); }).join("");
  const fresh = { closed: "kx_newly_installed_apps_stay_blocked", watched: "kx_they_work_with_a_screenshot_every_minute", open: "kx_they_work_with_no_review" }[s.newApps];
  return page(t("k_all_my_rules"), `<div>${label(t("kx_apps"))}<div class="card">${ruled.length ? ruled.map((a) => row(icon(a.app, a.label), a.label, ruleWords(a))).join("") : `<div class="row muted">${esc(t("kt_no_app_has_a_rule"))}</div>`}</div></div>
    ${ruled.some(watched) ? note("Eye", "green", t("kx_these_work_but_your_parent_sees")) : ""}
    <div class="card">${label(t("kx_protection"))}${row(box("Plus", "blue"), t("kx_new_apps"), t(fresh))}${row(box("Shield", "green"), t("kx_prevent_uninstall"), t("ke_phone_is_supervised"))}</div>
    <div class="card">${label(t("kz_bedtime_and_school"))}${restRows(s)}</div>
    <div class="card">${label(t("kx_added_on_this_phone"))}<p class="muted" style="padding-bottom:6px">${esc(t("kx_you_can_add_limits_yourself"))}</p>${locks}${row(box("Plus", "blue"), t("kx_add_a_restriction"), "", "own")}</div>
    ${note("Lock", "blue", t("kx_these_are_the_rules"))}${note("Phones", "blue", t("pc_shared_rules"))}`);
}

const OWN = [["block", "kx_block_an_app", "kx_it_wont_open_at_all"], ["limit", "kx_limit_an_app", "kx_a_set_amount_of_time_each_day"], ["hours", "kt_set_hours_for_an_app", "kx_closed_the_rest_of_the_day"], ["watch", "kx_supervise_an_app", "kx_your_parent_sees_screenshots_while"], ["quiet", "kt_a_rest_time_of_your_own", "kx_bedtime_school_or_quiet_time"]];
const OWN_LOOK = { ...LOCK_LOOK, hours: LOCK_LOOK.closed_hours };

const steps = (name, value, words) => `<div class="clock">${esc(words)}<div><button data-do="step" data-to="${name}" data-by="-15" aria-label="${esc(t("kt_x_earlier", words))}">${ic("Minus")}</button><b>${esc(clock(value))}</b><button data-do="step" data-to="${name}" data-by="15" aria-label="${esc(t("kt_x_later", words))}">${ic("Plus")}</button></div></div>`;
const whenever = (d) => `<div class="pair">${steps("start", d.start, t("kx_from"))}${steps("end", d.end, t("kx_until"))}</div><div>${label(t("kx_days"))}<div class="days">${[7, 1, 2, 3, 4, 5, 6].map((n) => `<button data-do="day" data-to="${n}" aria-pressed="${d.days.includes(n)}" aria-label="${esc(dayName(n, "long"))}">${esc(dayName(n, "narrow"))}</button>`).join("")}</div></div>`;

function own(s) {
  const d = ui.draft;
  if (!d) return page(t("kx_add_a_restriction"), `<p class="muted" style="font-size:16px;line-height:22px">${esc(t("kx_you_can_add_limits_yourself"))}</p><div class="card">${OWN.map(([k, a, b]) => row(box(...OWN_LOOK[k]), t(a), t(b), `own_kind:${k}`)).join("")}</div>`);
  const title = t(OWN.find(([k]) => k === d.kind)[1]);
  if (d.kind !== "quiet" && !d.app) {
    const q = (ui.query || "").toLowerCase(), found = s.installed.filter(([, l]) => l.toLowerCase().includes(q)).sort((a, b) => a[1].localeCompare(b[1]));
    return page(title, `<h2 style="font-size:24px;line-height:30px">${esc(t("kt_which_app"))}</h2><input class="field" id="query" value="${esc(ui.query || "")}" placeholder="${esc(t("kx_search_apps"))}" aria-label="${esc(t("kx_search_apps"))}">
      ${found.length ? `<div class="card">${found.map(([a, l]) => row(icon(a, l), l, "", `own_app:${esc(a)}`)).join("")}</div>` : `<p class="muted">${esc(t(s.installed.length ? "kx_no_app_matches" : "kx_no_apps_to_pick_from_yet"))}</p>`}`);
  }
  const head = d.app ? `<div class="card"><div class="row">${icon(d.app, d.label)}<b class="grow cut">${esc(d.label)}</b><button class="mini" style="background:var(--soft);color:var(--ink)" data-do="own_other">${esc(t("kt_choose_another"))}</button></div></div>` : `<p class="muted" style="font-size:16px;line-height:22px">${esc(t("kt_your_apps_rest"))}</p>`;
  const body = {
    block: () => `<p class="muted">${esc(t("kt_it_stays_closed_all_day"))}</p>`,
    limit: () => `<div class="card" style="padding:16px"><div class="center"><b style="font-size:38px;line-height:44px">${esc(longDur(d.limit))}</b><div class="muted">${esc(t("kt_a_day"))}</div></div><input type="range" id="limit" min="5" max="480" step="5" value="${d.limit}" aria-label="${esc(t("kx_time_a_day"))}"></div><p class="muted">${esc(t("kx_if_your_parent_set_a_shorter_limit"))}</p>`,
    hours: () => seg([["open_hours", t("kx_open_only")], ["closed_hours", t("kt_close_on")]], d.hours, "own_hours") + whenever(d),
    watch: () => `<div class="chips" role="radiogroup">${[300, 60, 30, 15].map((n) => `<button role="radio" aria-checked="${d.watch === n}" data-do="own_watch:${n}">${esc(n < 60 ? t("kt_x_sec", n) : t("kc_x_min", n / 60))}</button>`).join("")}</div><p class="muted">${esc(t("kx_your_parent_sees_a_screenshot_random"))}</p>`,
    quiet: () => whenever(d) + `<div>${label(t("kx_show_it_as"))}${seg([["", t("kx_quiet_time")], ["1", t("k_school")]], d.school, "own_school")}</div>`,
  }[d.kind]();
  const off = ["hours", "quiet"].includes(d.kind) && (!d.days.length || d.start === d.end);
  const add = d.kind === "quiet" ? t("kt_rest_from_x_to_x", clock(d.start), clock(d.end)) : t("kx_add_it");
  return page(title, head + body + note("Lock", "blue", t("kx_only_your_parent_can_remove_it")), button(add, "own_add", "", "", off));
}
/** The draft in the shape a lock has, to say it in the same words. */
const draftLock = (d) => ({ kind: d.kind === "hours" ? d.hours : d.kind, app: d.app, label: d.label, minutes: d.kind === "watch" ? d.watch : d.limit, window: { start: d.start, end: d.end || 1440, days: d.days }, school: !!d.school });

const picture = (s) => page(t("k_my_picture"), `<div class="stage" style="background:radial-gradient(circle at 50% 180px,rgba(255,255,255,.18) 120px,transparent 120.5px),radial-gradient(circle at 50% 180px,rgba(255,255,255,.16) 180px,transparent 180.5px),linear-gradient(135deg,${COLOURS[childColour(s)][2]},${COLOURS[childColour(s)][1]})"><img src="${childPicture(s)}" alt=""></div>
  ${label(t("k_who_looks_like_you"))}<div class="choices" role="radiogroup">${PICKED_FROM.map((c, i) => `<button class="choice tap" role="radio" aria-checked="${childPicture(s) === `ok_char_${c.toLowerCase()}.webp`}" data-do="character" data-to="${c}" aria-label="${esc(t("k_character_x", i + 1))}"><img src="ok_char_${c.toLowerCase()}.webp" alt=""></button>`).join("")}</div>
  ${label(t("kf_my_colour"))}<div class="swatches" role="radiogroup">${Object.keys(COLOURS).map((c, i) => `<button role="radio" aria-checked="${childColour(s) === c}" data-do="colour" data-to="${c}" aria-label="${esc(t("kf_colour_x", i + 1))}" style="background:linear-gradient(150deg,${COLOURS[c][0]},${COLOURS[c][5]} 60%)">${childColour(s) === c ? ic("Check") : ""}</button>`).join("")}</div>`, button(t("k_done"), "back"));

const settings = () => page(t("k_settings"), `<div class="card group">${label(t("kl_language"))}${seg([["auto", t("kl_auto")], ["en", "English"], ["ar", "العربية"]], prefs.lang, "set_lang")}<p class="muted" style="margin-top:8px">${esc(t("kv_language_note"))}</p></div>
  <div class="card group">${label(t("pc_look"))}${seg([["auto", t("kl_auto")], ["light", t("pc_light")], ["dark", t("pc_dark")]], prefs.look, "set_look")}</div>
  <div class="card group">${label(t("kv_text_size"))}${seg([["1", t("kv_text_normal")], ["1.15", t("kv_text_large")]], prefs.size, "set_size")}</div>
  <div class="card">${row(box("Code", "blue"), t("k_secure_code"), t("kz_secure_code_note"), "secure")}${row(box("Shield", "green"), t("kz_take_off"), t("ke_phone_is_supervised"))}</div>
  <p class="muted center">${esc(t("kw3_version_x", prefs.version))}</p>`);

const qr = (text) => { const rows = text.split("\n"), n = rows.length; return `<svg viewBox="0 0 ${n} ${n}" role="img" aria-label="${esc(t("k_pairing_qr_code"))}"><path d="${rows.map((r, y) => [...r].map((c, x) => (c === "1" ? `M${x} ${y}h1v1h-1z` : "")).join("")).join("")}"/></svg>`; };
const codeCard = () => `<div class="code"><div class="qr">${ui.code ? qr(ui.code.qr) : `<span class="dot"></span>`}</div><div class="grow"><div class="letters" aria-label="${esc(ui.code?.code)}">${[...(ui.code?.code || "········")].map((c) => `<span>${esc(c)}</span>`).join("")}</div><p class="muted" style="margin-top:7px">${esc(t("ky_or_enter_this_code"))}</p></div></div>${ui.codeWhy ? `<p style="color:var(--coral)">${esc(t("k_couldnt_get_a_pairing_code_check"))}</p>` : ""}`;
const secure = () => page(t("k_secure_code"), `<div class="card" style="padding:18px">${codeCard()}</div>${note("Shield", "green", t("kz_secure_page_note"))}`);

const PAGES = { rules, own, picture, settings, secure };
const TABS = { home, time, apps, me };
const MENU = [["home", "Home", "blue", "k_home", "k_time_and_apps"], ["time", "Clock", "blue", "k_my_time", "k_today_and_this_week"], ["apps", "Grid", "violet", "k_my_apps", "k_open_and_closed"], ["me", "User", "blue", "k_me", "kz_my_picture_and_rules"]];

const menu = () => `<div class="${ui.menu ? "open" : ""}" id="menu"><div class="fade" style="--fade:var(--${ui.tab === "home" ? "card" : "bg"})"></div><div class="scrim" data-do="menu"></div><div class="menu"><nav class="places">${MENU.map(([to, name, hue, title, line]) => `<button class="place ${hue}" data-do="tab" data-to="${to}" ${ui.tab === to ? 'aria-current="page"' : ""}>${ic(name)}<span><b>${esc(t(title))}</b><span>${esc(t(line))}</span></span></button>`).join("")}</nav>
  <button class="pill tap" data-do="menu" aria-expanded="${ui.menu}">${ic(ui.menu ? "Close" : "Menu")}${esc(t(ui.menu ? "k_close" : "k_menu"))}</button></div></div>`;

// Before a parent has joined.
const loading = () => `<div class="full sky question"><div class="face"><img src="ok_char_leo.webp" alt=""></div><h1>${esc(t("k_setting_up_okiddo_kids"))}</h1><p>${ui.linked === false ? esc(t("pc_not_running")) : ""}</p></div>`;
const naming = (s) => `<div class="full sky pairing"><div class="two"><img src="ok_grownup_nadia.webp" alt=""><img src="${childPicture({ ...s, character: ui.character })}" alt=""></div><div class="low"><div class="body"><h1>${esc(t("k_who_is_this_phone_for"))}</h1><p class="muted" style="font-size:16.5px;line-height:23px">${esc(t("k_so_your_parent_sees_who_this_phone"))}</p>
  <input class="field" id="name" maxlength="40" value="${esc(ui.name || "")}" placeholder="${esc(t("k_first_name"))}" aria-label="${esc(t("k_first_name"))}">${button(t("k_t_continue"), "name", "", "", !(ui.name || "").trim() || ui.busy)}</div></div></div>`;
const pairing = (s) => `<div class="full sky pairing"><div class="two"><img src="ok_grownup_nadia.webp" alt=""><img src="${childPicture(s)}" alt=""></div><div class="low"><div class="body"><h1>${esc(t("k_let_a_parent_scan_this"))}</h1><p class="muted" style="font-size:16.5px;line-height:23px">${esc(t("kc_they_open_okiddo"))}</p>${codeCard()}<div class="btn softly">${esc(t("k_waiting_for_a_parent"))}</div></div></div></div>`;

const question = (who, title, text, yes, no, act, id) => `<div class="full sky question" role="dialog" aria-modal="true"><div class="face"><img src="${parentPicture(who)}" alt=""></div><h1>${esc(title)}</h1><p>${esc(text)}</p>${ui.answerWhy ? `<div class="bad">${esc(ui.answerWhy)}</div>` : ""}<button class="btn white tap" data-do="answer" data-to="${act}" data-id="${esc(id)}" data-yes="1" ${ui.busy ? "disabled" : ""}>${esc(yes)}</button><button class="btn ghost tap" data-do="answer" data-to="${act}" data-id="${esc(id)}" ${ui.busy ? "disabled" : ""}>${esc(no)}</button></div>`;
function questions(s) {
  const [j] = s.joining, [l] = s.leaving, k = s.changedKeys.find((c) => !ui.later.includes(c.key));
  const parent = t("kc_a_parent_lower");
  if (j) return question(j.id, t(s.supervised ? "kv_can_another_parent_look_after_this_phone_too" : "k_can_a_parent_look_after_this_phone"), t("k_x_scanned_your_code_they_will_see", j.email || t("k_a_parent")), t("k_yes_approve"), t("k_no"), "join", j.id);
  if (l) return question(l.id, t("k_remove_x_as_a_parent", l.email || parent), t("k_x_asked_for_this_after_that_x_no", l.by || t("k_another_parent"), l.email || parent), t("k_remove"), t("k_keep"), "leave", l.id);
  if (k) return question(k.key.split("/")[0], t("k_is_this_your_parents_new_phone"), t("k_x_signed_in_to_okiddo_on_a_new", k.model || t("k_one_of_your_parents")), t("k_yes_approve"), t("k_not_now"), "key", k.key);
  return "";
}

// Sheets over a page.
const sheet = (body) => `<div class="back" data-do="close"></div><div class="sheet" role="dialog" aria-modal="true"><div class="grab"></div>${body}</div>`;
function appSheet(s) {
  const a = s.apps.find((x) => x.app === ui.app);
  if (!a) return "";
  const shut = a.rule?.blocked || a.isNew && a.closed, asked = waiting(s, ["UNLOCK_APP", "SUPERVISED_ACCESS", "LIFT_HOURS"], a.app);
  const open = allowed(a, s), title = asked ? t("ks_you_already_asked") : shut && !open ? t("kw_x_is_closed", a.label) : a.label;
  const line = asked ? t("ks_x_youll_hear", ago(asked.at, s.now)) : shut && !open ? t(a.isNew ? "kv_block_new_app" : "kv_block_closed") : [appLine(a, s), a.rule && ruleWords(a) !== t("k_open") ? ruleWords(a) : ""].filter(Boolean).join("\n");
  let acts = "";
  if (asked) acts = `<button class="btn softly tap" data-do="cancel" data-id="${esc(asked.id)}">${esc(t("ks_cancel_the_ask"))}</button>`;
  else if (shut && !open && !s.rest) acts = button(t("kv_ask_to_open_it"), "ask:UNLOCK_APP", "", "Send") + (a.isNew ? "" : button(t("k_ask_to_use_it_with_screenshots"), "ask:SUPERVISED_ACCESS", "softly") + `<p class="muted">${esc(t("k_ask_to_use_it_with_screenshots_2"))}</p>`);
  else if (a.closedByHours && !s.rest) acts = button(t("k_ask_for_any_time"), "ask:LIFT_HOURS", "", "Send") + `<p class="muted">${esc(t("k_ask_for_any_time_asks_your_parent"))}</p>`;
  else if (limited(a) && !s.rest) acts = button(t("k_ask_for_more_time"), "ask_time", "", "Plus");
  return sheet(`<div class="about">${icon(a.app, a.label)}<span class="grow"><h2>${esc(title)}</h2><span class="sub">${esc(line)}</span></span></div>${acts}`);
}
function askSheet(s) {
  const some = shown(s).filter((a) => limited(a) && !a.closedByHours).sort((a, b) => leftOf(a, s) - leftOf(b, s)).slice(0, 5), n = some.length + 1;
  const tile = (app, pic, name, line, half) => `<button class="tap ${half ? "half" : ""}" role="radio" aria-checked="${ui.askApp === app}" data-do="ask_app" data-to="${esc(app)}">${pic}<b class="cut">${esc(name)}</b>${line ? `<span class="cut muted">${esc(line)}</span>` : ""}</button>`;
  const tiles = some.map((a) => [a.app, icon(a.app, a.label), a.label, appLine(a, s, true)]).concat([["", box("Grid", "blue"), t("kz_every_app"), ""]]);
  return sheet(`<h2>${esc(t("k_ask_for_more_time"))}</h2>${label(t("kz_how_long"))}<div class="chips" role="radiogroup">${[15, 30, 60].map((m) => `<button class="tap" role="radio" aria-checked="${ui.askFor === m}" data-do="ask_for" data-to="${m}">${esc(m === 60 ? t("kz_1_hour") : t("kc_x_min", m))}</button>`).join("")}</div>
    ${label(t("kz_for_which_app"))}<div class="asktiles ${n === 1 ? "one" : n === 2 || n === 4 ? "two" : ""}" role="radiogroup">${tiles.map((x, i) => tile(...x, n === 5 && i > 2)).join("")}</div>
    ${button(t("kz_ask_for_x", ui.askFor === 60 ? t("kz_1_hour") : t("kc_x_min", ui.askFor)), "ask_send", "", "Send", ui.busy)}<p class="muted center">${esc(t("kz_parents_can_say"))}</p>`);
}
const READY = { HERE: "msg_here", ON_MY_WAY: "msg_on_my_way", CALL_ME: "msg_call_me", PICK_ME_UP: "msg_pick_me_up", HOMEWORK_DONE: "msg_homework_done" };
const messageSheet = () => sheet(`<h2>${esc(t("msg_title"))}</h2><p class="muted" style="font-size:16px;line-height:22px">${esc(t("msg_sheet_note"))}</p>${Object.entries(READY).map(([k, w]) => `<button class="btn softly tap" style="justify-content:flex-start" data-do="say" data-to="${k}" ${ui.busy ? "disabled" : ""}>${esc(t(w))}</button>`).join("")}`);
const helpSheet = () => sheet(`<div class="center" style="display:grid;justify-items:center;gap:10px"><span class="box coral large">${ic("Heart")}</span><h2>${esc(t("msg_help"))}</h2><p class="muted" style="font-size:16px;line-height:22px">${esc(t("msg_help_sheet_note"))}</p></div><button class="btn danger tap" data-do="say" data-to="HELP" ${ui.busy ? "disabled" : ""}>${esc(t("msg_help_now"))}</button>${button(t("msg_not_now"), "close", "quiet")}`);
const confirm = () => { const [title, line] = lockWords(draftLock(ui.draft)); return `<div class="back" data-do="close"></div><div class="ask"><div role="alertdialog" aria-modal="true"><h2>${esc(t("kx_x_question", title))}</h2><p>${esc(t("kx_x_period", line.replace(/\.$/, "")))}\n\n${esc(t("kx_you_cant_undo_this"))}</p>${button(t(ui.busy ? "kx_adding" : "kx_add_it"), "own_yes", "", "", ui.busy)}${button(t("k_cancel"), "close", "quiet")}</div></div>`; };
const SHEETS = { app: appSheet, ask: askSheet, message: messageSheet, help: helpSheet, confirm };

// A closed app. What can be asked for is what the phone offers for the same reason.
function closedPage(s) {
  const { app, label: name, reason } = ui.closed, a = s.apps.find((x) => x.app === app), limit = a?.rule?.limit;
  const ends = s.opensAt != null ? clock(s.opensAt) : "", quiet = s.rest?.end != null ? clock(s.rest.end) : ends;
  const openToday = a?.rule && !a.rule.ownClosed.length && !a.rule.scheduleBlocks ? [...a.rule.schedule, ...a.rule.ownOpen] : [];
  const [w] = openToday, oneOpen = openToday.length === 1 && w.days.includes(s.weekday) && w.start < w.end;
  const words = {
    limit: ["", t("kw_thats_all_your_x_for_today", name), limit ? t("kc3_you_used_your_x", longDur(limit)) : t("kv_block_time_used"), "MORE_TIME"],
    blocked: ["", t("kw_x_is_closed", name), t("kv_block_closed"), "UNLOCK_APP", "SUPERVISED_ACCESS"],
    closed_hours: ["", t("kc3_x_is_closed_right_now", name), t("kw_block_at_this_time", name), "UNLOCK_APP", "LIFT_HOURS"],
    outside_hours: ["", t("kc3_x_is_closed_right_now", name), oneOpen ? t("kc3_open_x_to_x", clock(w.start), clock(w.end)) : t("kw_block_set_hours", name), "UNLOCK_APP", "LIFT_HOURS"],
    review: ["mint", t("kc3_x_is_new_here", name), t("kv_block_new_app"), "UNLOCK_APP"],
    bedtime: ["night", t("k_bedtime"), ends ? t("ks_block_bedtime_until_x", ends) : t("kv_block_bedtime"), "EXTEND_BEDTIME"],
    school: ["", t("kw_school_time"), ends ? t("ks_block_school_until_x", ends) : t("kv_block_school"), "USE_IN_SCHOOL"],
    all_closed: ["", t("kw_apps_are_closed_for_now"), s.rest?.until ? t("kv_block_closed_until", clockOf(s.rest.until)) : t("kv_block_closed"), "UNLOCK_APP"],
    quiet: ["mint", t("kx_quiet_time"), quiet ? t("kc3_block_quiet_ends_at_x", quiet) : t("kc3_block_quiet")],
  };
  const [tone, title, line, ask, second] = words[reason] || words.blocked;
  const about = (r) => r.app === app || ask === "EXTEND_BEDTIME" && r.kind === ask;
  const mine = s.asks.filter(about), pending = mine.find((r) => r.status === "PENDING"), yes = mine.find((r) => r.status === "APPROVED" && r.answeredAt > ui.closed.at);
  const held = mine.some((r) => r.status === "DENIED" && s.now - r.answeredAt < 3600000);
  const ASK = { MORE_TIME: t("kw_ask_for_x_more_minutes", 15), EXTEND_BEDTIME: t("kw_ask_to_stay_up_x_minutes", 15), USE_IN_SCHOOL: t("kv_ask_to_use_it_at_school"), UNLOCK_APP: t(reason === "blocked" ? "kw_ask_to_use_this_app" : "kv_ask_to_open_it") };
  const SECOND = { SUPERVISED_ACCESS: ["k_ask_to_use_it_with_screenshots", "kw_parent_would_see_screenshots"], LIFT_HOURS: ["kw_ask_to_remove_the_set_hours", "kw_so_you_can_use_it_at_any_time"] }[second];
  let acts;
  if (yes) acts = `<div class="asked yes">${box("Check", "green")}<span class="grow"><b>${esc(yes.kind === "EXTEND_BEDTIME" ? t("kv_you_can_stay_up") : t("kv_x_is_open_again", name))}</b><span class="sub">${esc(t("kq_they_said_yes"))}</span></span></div>`;
  else if (pending) acts = `<div class="asked"><span class="dot"></span><span class="grow"><b>${esc(t("kv_sent_to_your_parents"))}</b><span class="sub">${esc(t("kz_x_they_can_say", ago(pending.at, s.now)))}</span></span><button class="mini tap" data-do="cancel" data-id="${esc(pending.id)}">${esc(t("k_cancel"))}</button></div>`;
  else if (held) acts = `<div class="asked no">${box("Clock", "coral")}<span class="grow"><b>${esc(t("kv_not_right_now"))}</b><span class="sub">${esc(t("kc3_you_can_ask_again_later"))}</span></span></div>`;
  else acts = (ask ? `<button class="btn tap" data-do="closed_ask:${ask}" ${ui.busy ? "disabled" : ""}>${ic("Send", "turn", 22)}${esc(ASK[ask])}</button>` : "") + (SECOND ? `<button class="btn softly tap" data-do="closed_ask:${second}" ${ui.busy ? "disabled" : ""}><span>${esc(t(SECOND[0]))}</span><small>${esc(t(SECOND[1]))}</small></button>` : "");
  return `<div class="full closed ${tone}" role="dialog" aria-modal="true"><div class="ringed"><img src="${childPicture(s)}" alt="" style="background:${childFill(s)}"><span class="badge">${icon(app, name)}</span></div><h1>${esc(title)}</h1><p>${esc(line)}</p>${acts}${button(t("pc_close_page"), "closed_done", "quiet")}</div>`;
}

const ringPage = (s) => { const ok = ui.ring.ok; return `<div class="full ringing ${ok ? "ok" : ""}" role="alertdialog" aria-modal="true"><div class="beacon"><i></i><i></i><b>${ok ? `<img src="${childPicture(s)}" alt="">` : ic("Bell")}</b></div><h1>${esc(t(ok ? "k_they_know_youre_okay" : "kv_your_family_is_ringing_you"))}</h1><p>${esc(ok ? t("kc2_the_ringing_stopped") : ui.ring.message ? `"${ui.ring.message}"` : t("k_your_family_is_trying_to_reach_you"))}</p>${ok ? button(t("k_done"), "ring_done") : button(t("k_im_okay_stop_ringing"), "ring_ok") + button(t("k_snooze_5_minutes"), "ring_later", "softly")}</div>`; };
