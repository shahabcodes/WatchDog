// Builds the three programs and then the one setup file that carries them:
//   node windows/pack.mjs      -> windows/target/pack/release/OkiddoKidsSetup.exe
// It isn't signed: that needs a certificate, and belongs to a release.
import { execFileSync } from "node:child_process";
import { copyFileSync, statSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const built = path.join(here, "target/release");
const cargo = (args, env) => execFileSync("cargo", args, { cwd: here, stdio: "inherit", env: { ...process.env, ...env } });
cargo(["build", "--release", "--locked", "-p", "okiddo-agent", "-p", "okiddo-window", "-p", "okiddo-guard"]);
// Built apart from the others, so that neither replaces the other's program.
cargo(["build", "--release", "--locked", "-p", "okiddo-guard", "--target-dir", "target/pack"], { OKIDDO_FILES: built });
const setup = path.join(here, "target/pack/release/OkiddoKidsSetup.exe");
copyFileSync(path.join(here, "target/pack/release/okiddo-guard.exe"), setup);
console.log(`${setup}: ${(statSync(setup).size / 1e6).toFixed(1)} MB`);
