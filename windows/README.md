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

Set `OKIDDO_PROJECT` (the Firebase project) and `OKIDDO_API_KEY` (a web key of that project, not the
Android one) when building. Neither is kept in this repository. The server tells a computer apart by
`device.guard.kind`, and a computer says when it is being switched off, so a PC that is off is not
reported as missing until three days have passed (`functions/lib/device.js`).

## Taking it off

`okiddo-guard.exe uninstall`, or Windows' list of apps. It needs an administrator, and it refuses
while a parent looks after the computer: the parent removes the computer in Okiddo first.

If the child's Windows account was deleted while a parent still looked after it, setup can't ask
any more; that case still needs an answer.

## Before it can go live

- Decide whether a second parent may join with only the child's yes, as on the phones today.
- The server and Okiddo changes for computers must be deployed and released first.
- Computers have no app check. It is off on the server today; once it is turned on, they need one.
- Updates need a signing key (`OKIDDO_UPDATE_KEY`, the public half, and `OKIDDO_UPDATE_URL` when
  building). It costs nothing; the private half stays out of this repository.
- Without a paid signing certificate the setup file works, but Windows warns before opening it, and a
  PC with Smart App Control on refuses it.
- Setup and the service must be tried on a spare PC, and a game with anti-cheat on a gaming PC.
