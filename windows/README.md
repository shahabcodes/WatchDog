# Okiddo Kids for Windows

Written in Rust. It talks only to the local test server so far (see "Before it can go live").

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
```

After a new word or icon in the phone app, run `python crates/okiddo-window/make_ui.py`.

## Taking it off

`okiddo-guard.exe uninstall`, or Windows' list of apps. It needs an administrator, and it refuses
while a parent looks after the computer: the parent removes the computer in Okiddo first.

If the child's Windows account was deleted while a parent still looked after it, setup can't ask
any more; that case still needs an answer.

## Before it can go live

- Decide whether a second parent may join with only the child's yes, as on the phones today.

- The server must accept a computer without the phones' app check, and know "Computer" as a device.
- The setup file needs a signing certificate, and updates a signing key (`OKIDDO_UPDATE_KEY`, the
  public half, and `OKIDDO_UPDATE_URL` when building).
- Setup and the service must be tried on a spare PC, and a game with anti-cheat on a gaming PC.
