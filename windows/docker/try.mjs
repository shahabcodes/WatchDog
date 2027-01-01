// The whole life of an installed Okiddo Kids, in a throwaway Wine inside Docker: set up, ended, set
// up again, looked after by a parent, and taken off. Needs the local test server and `node pack.mjs`.
//   docker build -t okiddo-wine windows/docker && node windows/docker/try.mjs
// Wine isn't Windows: it says nothing about other accounts' rights, safe mode or the password question.
import { execFileSync } from "node:child_process";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const box = `okiddo-try-${process.pid}`;
const docker = (...args) => execFileSync("docker", args, { encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] }).trim();
const inside = (line) => docker("exec", box, "sh", "-c", `${line} 2>/dev/null | tr -d '\\r' || true`);
const wait = (ms) => new Promise((done) => setTimeout(done, ms));
async function until(what, look, seconds = 30) {
  for (const end = Date.now() + seconds * 1000; Date.now() < end; await wait(300)) {
    const found = await look();
    if (found) return console.log(`ok    ${what}`), found;
  }
  throw new Error(`never: ${what}\n${inside("ps ax -o pid,args | grep -i okiddo; ls '/pc/drive_c/Program Files/Okiddo Kids/Data'")}`);
}
const program = (name) => inside(`ps ax -o pid,args | grep -i '[o]kiddo-${name}.exe' | awk '{print $1}'`);
const files = () => inside("ls '/pc/drive_c/Program Files/Okiddo Kids'");
const setup = (...words) => inside(`timeout 60 wine /tmp/setup.exe ${words.join(" ")} >/dev/null; echo $?`);
/** Asks to take it off and answers each message with Enter; gives what the messages said. */
async function takeOff() {
  docker("exec", "-d", box, "wine", "C:\\Program Files\\Okiddo Kids\\okiddo-guard.exe", "uninstall");
  const said = await until("taking it off asks something", () => inside("xdotool search --onlyvisible --class okiddo-guard"));
  inside("import -window root /tmp/asked.png");
  await wait(500);
  for (const id of said.split("\n")) inside(`xdotool windowfocus ${id} key --window ${id} Return`);
  await wait(2500);
}
const owner = { Authorization: "Bearer owner", "Content-Type": "application/json" };
const store = "http://127.0.0.1:18080/v1/projects/demo-okiddo/databases/(default)/documents";

try {
  docker("run", "-d", "--name", box, "-e", "DISPLAY=:7", "-v", `${path.join(here, "../target/pack/release")}:/setup:ro`,
    "okiddo-wine", "sh", "-c", "Xvfb :7 & for p in 19099 18080 15001 19199; do socat TCP-LISTEN:$p,bind=127.0.0.1,fork,reuseaddr TCP:host.docker.internal:$p & done; sleep 600");
  docker("exec", box, "cp", "/setup/OkiddoKidsSetup.exe", "/tmp/setup.exe"); // none start from a shared folder
  const before = new Set((await (await fetch(`${store}/children?pageSize=300`, { headers: owner })).json()).documents?.map((d) => d.name));

  if (setup("install", "--silent") !== "0") throw new Error("setup said no");
  console.log("ok    set up");

  // A hidden build keeps out of the list of installed apps and leaves no shortcut.
  const hidden = !!process.env.OKIDDO_HIDDEN;
  const listedHidden = () =>
    inside("wine reg query 'HKLM\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\OkiddoKids' /v SystemComponent")
      .toLowerCase().includes("0x1");
  const shortcut = () => inside("ls '/pc/drive_c/ProgramData/Microsoft/Windows/Start Menu/Programs/' | grep -i okiddo");
  if (hidden) {
    if (!listedHidden()) throw new Error("hidden build still shows among the installed apps");
    if (shortcut()) throw new Error("hidden build left a Start-menu shortcut");
    console.log("ok    hidden: kept out of the apps list, no shortcut");
  } else {
    if (listedHidden()) throw new Error("a plain build hid itself from the apps list");
    if (!shortcut()) throw new Error("a plain build left no Start-menu shortcut");
    console.log("ok    plain: listed among the apps, with a shortcut");
  }
  const first = await until("the service started both programs", () => program("agent") && program("kids") && program("agent"));
  docker("exec", box, "kill", "-9", first);
  await until("the one that keeps the rules is back after it was ended", () => { const now = program("agent"); return now && now !== first; });
  if (setup("install", "--silent") !== "0") throw new Error("setup over itself said no");
  await until("it runs again after setup over itself", () => program("agent") && program("kids"));

  const child = await until("it signed in", async () => {
    const all = (await (await fetch(`${store}/children?pageSize=300`, { headers: owner })).json()).documents ?? [];
    return all.find((d) => !before.has(d.name))?.name;
  });
  const parents = (values) => fetch(`http://127.0.0.1:18080/v1/${child}?updateMask.fieldPaths=linkedParents`, {
    method: "PATCH", headers: owner, body: JSON.stringify({ fields: { linkedParents: { arrayValue: { values } } } }),
  });
  await parents([{ stringValue: "made-up-parent" }]);
  await wait(2000);
  await takeOff();
  if (!files().includes("okiddo-agent.exe") || !program("agent")) throw new Error("it was taken off while a parent looks after it");
  console.log("ok    it stays while a parent looks after the PC");
  await parents([]);
  await wait(2000);
  await takeOff();
  await until("it is gone once no parent does", () => !files().includes("okiddo-agent.exe") && !program("agent") && !program("kids"));
  const left = inside("wine reg query 'HKLM\\System\\CurrentControlSet\\Services\\OkiddoKids' | grep ImagePath");
  if (left) throw new Error(`the service is still listed: ${left}`);
  console.log("ok    nothing is left in Windows' lists");
} catch (e) {
  console.error(e.message);
  process.exitCode = 1;
} finally {
  docker("rm", "-f", box);
}
