// Runs both programs as a child would have them, against the local test server, and clicks through
// the real window. Build first: `cargo build --release`, `cargo build -p okiddo-windows --examples`
// and `cargo test -p okiddo-agent --no-run`.
//   node windows/crates/okiddo-window/tests/window.mjs [folder for pictures] [--ring]
// With --ring it only checks, for two minutes, that a ring nobody answers ends by itself.
import { spawn, execFileSync } from "node:child_process";
import { mkdirSync, mkdtempSync, readdirSync, statSync, writeFileSync } from "node:fs";
import net from "node:net";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const target = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../../../target");
const pictures = path.resolve(process.argv[2] ?? mkdtempSync(path.join(os.tmpdir(), "okiddo-pictures-")));
const home = mkdtempSync(path.join(os.tmpdir(), "okiddo-window-"));
const pipe = `\\\\.\\pipe\\OkiddoStage${process.pid}`;
const wait = (ms) => new Promise((ok) => setTimeout(ok, ms));
const started = [];
const run = (exe, args, env = {}) => {
  const p = spawn(exe, args, { env: { ...process.env, ...env }, stdio: ["ignore", "ignore", "inherit"] });
  started.push(p);
  return p;
};
const until = async (what, look, limit = 15000) => {
  const start = performance.now();
  while (performance.now() - start < limit) {
    const found = await look().catch(() => null);
    if (found) return { found, ms: Math.round(performance.now() - start) };
    await wait(15);
  }
  throw Error(`waited too long: ${what}`);
};

/** The parent, played by the agent's test program. */
async function parent() {
  const deps = path.join(target, "debug/build/okiddo-agent");
  const made = (f) => statSync(path.join(deps, f)).mtimeMs;
  const [exe] = readdirSync(deps, { recursive: true }).filter((f) => /with_a_parent-\w+\.exe$/.test(f)).sort((a, b) => made(b) - made(a));
  run(path.join(deps, exe), ["a_stage_for_the_window", "--ignored", "--nocapture"], { OKIDDO_STAGE: pictures });
  const connect = () => new Promise((ok) => {
    const s = net.connect(18978, "127.0.0.1", () => ok(s));
    s.on("error", () => ok(null));
  });
  const { found: way } = await until("the parent", connect);
  let kept = "";
  const waiting = [];
  way.setMaxListeners(0);
  way.on("data", (d) => {
    kept += d;
    for (let i; (i = kept.indexOf("\n")) >= 0; kept = kept.slice(i + 1)) waiting.shift()(JSON.parse(kept.slice(0, i)));
  });
  const tell = (v) => new Promise((ok, no) => { way.once("close", () => no(Error("the parent stopped"))); waiting.push(ok); way.write(JSON.stringify(v) + "\n"); });
  return Object.assign(tell, { end: () => way.end() });
}

/** The page inside the window. */
async function pageOf(port) {
  const look = async () => (await (await fetch(`http://127.0.0.1:${port}/json`)).json()).find((t) => t.type === "page" && t.url.startsWith("http://okiddo.localhost"));
  const { found } = await until("the page", look);
  const way = new WebSocket(found.webSocketDebuggerUrl);
  await new Promise((ok, no) => { way.onopen = ok; way.onerror = no; });
  const waiting = new Map();
  let n = 0;
  way.onmessage = ({ data }) => { const v = JSON.parse(data); waiting.get(v.id)?.(v.result); waiting.delete(v.id); };
  const send = (method, params) => new Promise((ok, no) => {
    const id = ++n;
    waiting.set(id, ok);
    way.send(JSON.stringify({ id, method, params }));
    setTimeout(() => no(Error(method)), 8000);
  });
  const js = async (expression) => {
    const r = await send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
    if (r.exceptionDetails) throw Error(r.exceptionDetails.exception?.description ?? "page error");
    return r.result.value;
  };
  return {
    js,
    text: () => js("document.body.innerText"),
    click: (what) => until(`a button "${what}"`, () => js(`(() => {
      const words = ${JSON.stringify(what)};
      const b = [...document.querySelectorAll("#over button, #page:not([inert]) button")].find((b) => b.innerText.includes(words));
      b?.click();
      return !!b;
    })()`), 3000),
    type: (id, text) => js(`(() => {
      const i = document.getElementById(${JSON.stringify(id)});
      i.value = ${JSON.stringify(text)};
      i.dispatchEvent(new Event("input", { bubbles: true }));
    })()`),
    picture: async (name) => {
      await wait(350);
      const { data } = await send("Page.captureScreenshot", { format: "png" });
      writeFileSync(path.join(pictures, name), Buffer.from(data, "base64"));
    },
  };
}

const say = (what, ms) => console.log(`${ms === undefined ? "     ok" : String(ms).padStart(4) + " ms"}  ${what}`);
const release = (name) => path.join(target, "release", name);
let failed;
try {
  mkdirSync(pictures, { recursive: true });
  const tell = await parent();
  const agent = run(release("okiddo-agent.exe"), [path.join(home, "agent"), pipe]);
  const port = 18979;
  const env = { LOCALAPPDATA: home, WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS: `--remote-debugging-port=${port}` };
  const began = performance.now();
  const kids = run(release("okiddo-kids.exe"), [pipe], env);
  const page = await pageOf(port);
  await until("the first page", async () => (await page.text()).length > 10);
  say("the window opened for the first time", Math.round(performance.now() - began));
  const sees = async (words, limit) => (await until(`"${words}" on the page`, async () => (await page.text()).includes(words), limit)).ms;

  await sees("Who is this computer for?");
  await page.picture("01-name.png");
  await page.type("name", "Adam");
  await page.click("Continue");
  say("name, then the code", await sees("Let a parent scan this"));
  const { found: code } = await until("a code", () => page.js("ui.code?.code"));
  await page.picture("02-code.png");
  await tell({ do: "scan", code });
  say("the parent's scan arrived", await sees("Can a parent look after this computer?"));
  await page.picture("03-parent.png");
  await page.click("Yes, approve");
  say("joined", await sees("You're protected"));
  await tell({ do: "keys" });

  if (process.argv.includes("--ring")) {
    const at = Date.now();
    await tell({ do: "put", path: "live/ring", doc: { active: true, message: "", nonce: at, requestedAtMillis: at } });
    await sees("Your family is ringing you");
    await until("the ring ended", async () => !(await page.text()).includes("is ringing you"), 130000);
    say("nobody answered, and the ringing ended by itself after", Date.now() - at);
    process.exitCode = 0;
    throw null;
  }

  const rule = (r) => tell({ do: "rule", rule: { p: "win.sample_app", l: "Sample", dl: -1, w: 0, sch: [], b: false, ...r } });
  await rule({ dl: 45 });
  say("a new limit is on the window", await sees("45m"));
  await page.picture("04-home.png");
  await rule({ b: true });
  say("a block is on the window", (await until("closed on Home", () => page.js(`s.apps.some((a) => a.app === "win.sample_app" && a.closed === "blocked")`))).ms);

  // A closed app: the page for it comes by itself.
  const opened = performance.now();
  run(path.join(target, "debug/examples/sample_app.exe"), []);
  await sees("sample_app is closed").catch(async (e) => {
    await tell({ do: "picture", name: "failed.jpg" });
    throw Error(`${e.message}; apps: ${JSON.stringify(await page.js("s.apps"))}`);
  });
  say("from starting a closed app to its page", Math.round(performance.now() - opened));
  await page.picture("05-closed.png");
  await tell({ do: "picture", name: "06-screen.jpg" });
  await page.click("Ask to use this app");
  say("the ask was sent", await sees("Sent to your parents"));
  await page.picture("07-asked.png");
  const [{ id }] = await tell({ do: "list", path: "requests" });
  const yes = { status: "APPROVED", respondedAtMillis: Date.now(), grantUntilMillis: Date.now() + 15 * 60000 };
  await tell({ do: "put", path: `requests/${id}`, doc: yes, fields: Object.keys(yes) });
  say("the parent's yes arrived", await sees("They said yes"));
  await until("the page closed itself", async () => !(await page.js("!!ui.closed")));

  await page.click("Message home");
  await page.click("I'm here");
  say("a message home", await sees("Sent to your parents"));
  const go = async (tab, words, name) => { await page.click("Menu"); await page.click(tab); await sees(words); await page.picture(name); };
  await go("My time", "Bedtime and school", "08-time.png");
  await go("My apps", "Everything they set", "09-apps.png");
  await page.click("My own rule");
  await page.click("A time a day for an app");
  await sees("Which app?");
  await page.picture("10-which-app.png");
  await page.js(`document.querySelector("[data-do^=own_app]").click()`);
  await page.click("Add it");
  await sees("You can't undo this");
  await page.js(`document.querySelector("[data-do=own_yes]").click()`);
  say("a rule of their own was added", await sees("Added. Only your parent"));
  await until("the sheet closed", () => page.js("!ui.sheet"));
  await page.click("All my rules");
  await sees("Added on this computer");
  await page.picture("11-rules.png");
  await page.js("ACTS.back(); draw()");
  await go("My picture and rules", "Supervised by", "12-me.png");
  await sees("@example.test");
  await page.picture("12-me.png");

  const at = Date.now();
  await tell({ do: "put", path: "live/ring", doc: { active: true, message: "Dinner is ready", nonce: at, requestedAtMillis: at } });
  say("Ring arrived", await sees("Your family is ringing you"));
  await page.picture("13-ring.png");
  await page.click("I'm okay, stop ringing");
  await sees("They know you're okay");
  const stopped = async () => (await tell({ do: "list", path: "live" })).some((d) => d.id === "ring" && d.fields.active === false);
  say("the parent saw it stop", (await until("the ring stopped", stopped)).ms);
  await page.click("Done");

  // At rest: put away, and after a minute without pages in memory.
  const tree = () => JSON.parse(execFileSync("powershell", ["-NoProfile", "-Command", `
    $all = Get-CimInstance Win32_Process -Property ProcessId,ParentProcessId,WorkingSetSize,PrivatePageCount
    $ids = @(${kids.pid}); do { $n = $ids.Count; $ids = @($ids + ($all | ? { $ids -contains $_.ParentProcessId }).ProcessId | Select -Unique) } while ($ids.Count -gt $n)
    $mine = $all | ? { $ids -contains $_.ProcessId }
    @{ n = $mine.Count; mb = ($mine | Measure PrivatePageCount -Sum).Sum / 1e6 } | ConvertTo-Json`]).toString());
  const shown = tree();
  console.log(`with the window open: ${shown.n} programs, ${shown.mb.toFixed(0)} MB their own`);
  await tell({ do: "close", title: "Okiddo Kids" });
  const gone = async () => !(await (await fetch(`http://127.0.0.1:${port}/json`)).json()).length;
  const alive = () => gone().catch(() => true);
  const { ms: dropped } = await until("the pages were let go", alive, 80000);
  await wait(3000);
  const rest = tree();
  console.log(`${Math.round(dropped / 1000)} s after closing it: ${rest.n} programs, ${rest.mb.toFixed(0)} MB their own`);
  const cost = async () => [await tell({ do: "cost", pid: agent.pid }), await tell({ do: "cost", pid: kids.pid })];
  const before = await cost();
  await wait(15000);
  const after = await cost();
  for (const [i, name] of ["okiddo-agent", "okiddo-kids"].entries()) {
    const share = ((after[i].cpu - before[i].cpu) / 15 / os.cpus().length) * 100;
    console.log(`${name}: ${after[i].mb.toFixed(1)} MB (${after[i].own.toFixed(1)} its own), ${share.toFixed(4)}% of this PC's processor`);
  }
  const again = performance.now();
  run(release("okiddo-kids.exe"), [pipe], env);
  const second = await pageOf(port);
  await until("Home again", async () => (await second.text()).includes("Menu"));
  say("opened again from nothing", Math.round(performance.now() - again));
  tell.end();
} catch (e) {
  failed = e;
} finally {
  for (const p of started) {
    if (p.exitCode !== null) continue;
    try { execFileSync("taskkill", ["/pid", String(p.pid), "/t", "/f"], { stdio: "ignore" }); } catch { /* already gone */ }
  }
}
if (failed) {
  console.error(failed);
  process.exit(1);
}
console.log(`pictures: ${pictures}`);
