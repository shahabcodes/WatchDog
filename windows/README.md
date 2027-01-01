# Okiddo Kids for Windows

Written in Rust. A build talks to the local test server unless it is
told otherwise (see "A build for the live server").

| Crate | What it is |
| --- | --- |
| `okiddo-core` | The rules: limits, hours, Bedtime, grants, encryption. No Windows, no network. |
| `okiddo-link` | Firebase: sign-in, functions, Firestore's live updates. |
| `okiddo-windows` | What it asks of Windows: the app in front, closing it, icons, screenshots, protected files. |
| `okiddo-agent` | The program that keeps the rules (`okiddo-agent.exe`). |
| `okiddo-window` | What the child sees (`okiddo-kids.exe`): tray icon, notices and pages. |
| `okiddo-guard` | The Windows service that keeps both running, and setup (`okiddo-guard.exe`). |

The service runs as Windows itself. It starts the agent, also as Windows itself, on the child's
screen, and the window as the child. The window can only ask over a named pipe, and the agent only
takes asks, answers and stricter rules from it. Nothing goes inside a game or draws over one.

## Build and test

```
cargo test --workspace                     # no server needed
firebase emulators:start --config firebase.windows.json --project demo-okiddo   # from the repo's root
cargo build --release && cargo build -p okiddo-windows --examples
cargo test -p okiddo-agent --test with_a_parent -- --ignored
cargo test -p okiddo-windows --test real_windows -- --ignored --test-threads=1
node crates/okiddo-window/tests/window.mjs # clicks through the real window
node pack.mjs                              # target/pack/release/OkiddoKidsSetup.exe
docker build -t okiddo-wine docker && node docker/try.mjs   # installs it, ends it, takes it off
```

`try.mjs` runs setup and the service in Wine, in a throwaway Docker container. Wine is not Windows:
it says nothing about other accounts' rights, safe mode or the administrator's password question.
The tests that close real apps need an unlocked screen.

After a new word or icon in the phone app, run `python crates/okiddo-window/make_ui.py`.

## A build for the live server

Set these when building (none is kept in this repository):

- `OKIDDO_PROJECT` — the Firebase project id.
- `OKIDDO_API_KEY` — a Firebase **Web** API key of that project (the app signs in over the Identity
  Toolkit REST API). It must **not** be restricted to Android apps, or the desktop is turned away; use
  the project's Web API key, or a key with no application restriction (restrict it by API instead:
  Identity Toolkit and Token Service). This is a console setting; the Android app's own key is separate.
- `OKIDDO_UPDATE_KEY` and `OKIDDO_UPDATE_URL` — so the app looks for and accepts signed updates (below).
- `OKIDDO_HIDDEN` (optional) — build the hidden version (no tray icon, no Start-menu shortcut, kept out
  of the list of installed apps). Left unset, the app is in plain sight.

The server tells a computer apart by `device.guard.kind`, and a computer says when it is being switched
off, so a PC that is off is not reported as missing until three days have passed (`functions/lib/device.js`).

### Signing updates

The update key is free to make — no certificate, no paid anything:

```
openssl ecparam -name prime256v1 -genkey -noout -out update-key.private.pem   # keep secret, off this repo
openssl ec -in update-key.private.pem -pubout -conv_form uncompressed -outform DER \
  | tail -c 65 | base64 -w0 > tools/update-key.public.txt                      # OKIDDO_UPDATE_KEY
```

The public half (`tools/update-key.public.txt`) is built in as `OKIDDO_UPDATE_KEY`; the private half signs
each release and never leaves your hands. To publish a release, put the new `OkiddoKidsSetup.exe` online,
then sign a manifest and put it where `OKIDDO_UPDATE_URL` points:

```
tools/sign-update.sh update-key.private.pem 0.3.0 OkiddoKidsSetup.exe https://.../OkiddoKidsSetup.exe > manifest.json
cargo run -p okiddo-guard --example verify_update -- "$(cat tools/update-key.public.txt)" manifest.json
```

The app installs an update only when it is a newer version and its signature and SHA-256 both match
(`okiddo-guard/src/update.rs`).

### Keeping it on the PC

The service is locked so that an administrator can see and start it but cannot stop, reconfigure or
delete it through services.msc or `sc` — only the gated `uninstall` (which unlocks it first, once no
parent looks after the PC) takes it off. SYSTEM keeps full control. This stops the everyday ways of
removing it; an administrator who deliberately rewrites the service's permissions, boots into safe mode
or reaches the disk from outside Windows can still remove it — no app running as software can prevent
that, and Okiddo tells the parent so when the child's account is an administrator.

## Taking it off

`okiddo-guard.exe uninstall`, or Windows' list of apps. It needs an administrator, and it refuses
while a parent looks after the computer: the parent removes the computer in Okiddo first.

If the child's Windows account was deleted while a parent still looked after it, setup can't ask
any more; that case still needs an answer.

## Before it can go live

- Decide whether a second parent may join with only the child's yes, as on the phones today.
- The server and Okiddo changes for computers must be deployed and released first.
- Computers have no app check. It is off on the server today; once it is turned on, they need one.
- Make the update signing key (see "Signing updates" above) and set where updates are told and kept.
- Without a paid signing certificate the setup file works, but Windows warns before opening it, and a
  PC with Smart App Control on refuses it.
- Setup and the service must be tried on a spare PC, and a game with anti-cheat on a gaming PC.
