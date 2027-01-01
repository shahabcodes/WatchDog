# Proposal for review: self-removal when a parent removes the computer

**For:** aurabytee (supervisor / required release reviewer)
**Status:** awaiting your decision — nothing is built yet
**Scope:** Okiddo Kids for Windows (the child/monitored app)

This change touches how the Windows enforcement can be taken off a PC, so by our
rule it does not get built or shipped without your approval, even though Shahab
asked for it. This document is here so you can decide. It proposes behaviour; it
is not the change itself.

---

## In one line

Today, when a parent removes a computer from the family in the Okiddo app, the
Windows app stays installed until someone runs an uninstall on the PC. The
proposal is to make the Windows app **remove itself automatically** at that
point.

## What happens today

- The service `OkiddoKids` runs as Windows itself, auto-starts, and is locked so
  that even an administrator cannot stop, reconfigure or delete it through the
  normal tools.
- The only sanctioned way off is `okiddo-guard.exe uninstall` (needs an
  administrator), and it **refuses while a parent still supervises the PC**. The
  parent must first remove the computer in the Okiddo app; only then does
  uninstall go through.
- So removal already requires a real parent action. What it also requires today
  is a manual step on the PC after that.

## What would change

- Nothing about *who* can cause removal, or *when* it is allowed. The gate stays
  exactly the same: a parent must remove the computer in the app first.
- The only change: once the app has **confirmed** that the parent removed it, the
  service tears itself down on its own (it runs as Windows itself, so this needs
  no password prompt), instead of waiting for someone to run the uninstall
  command.

## Why the security part is already safe

The signal the app would act on already exists and is already hardened (this is
the part that normally worries us, and it is done):

- The "is a parent still supervising?" answer is read **only from our own agent**,
  over a private channel, and the app checks that the program answering really is
  our agent. A different program pretending to answer is not believed.
- If the app **cannot confirm** the answer, it treats that as "don't know" and
  does **nothing** — it fails safe. It only acts on a confirmed "a parent removed
  this computer."
- This means the child **cannot fake** "nobody supervises me" to make the app
  remove itself. Pulling the network cable, deleting local files, or changing the
  clock does not produce a "removed" signal — it produces "don't know," which does
  nothing.

So the child cannot use this to escape supervision. The authority to remove stays
with the parent, exactly as it is today.

## What is genuinely worth your decision

These are the reasons this is in front of you rather than just done:

1. **It is a phone-initiated teardown of the restrictions.** Whoever can remove the
   computer in the Okiddo app can now, with that one action, make the Windows
   enforcement disappear completely and automatically. Today that same person can
   already do it in two steps; this makes it one. The question is whether you want
   removal to be that frictionless.

2. **It becomes instant and irreversible.** Today, after a parent removes the
   computer, there is a grace period — the app is still installed, so the parent
   can change their mind and re-add the computer and supervision simply resumes.
   With self-removal, the moment the parent removes the computer the app is **gone**;
   bringing the PC back under supervision means a **full reinstall and re-pair**.
   For a self-control setup this matters: a removal made in a weak moment can't be
   quietly walked back.

3. **Who holds removal authority.** This feature is only as strong as the rule that
   **only you** (not Shahab) can remove the computer in the app. If Shahab also has
   parent access to his own family, then this hands him a one-click self-escape.
   Recommendation: keep removal authority with you alone.

## Safeguards proposed (to make it approvable)

If you approve, I'd build it with these in place, and you can require or drop any:

- **Confirmed transition only.** The app removes itself only when it has first been
  genuinely supervised and then confirms a parent removed it — never on a fresh,
  not-yet-paired install, never on "don't know."
- **A waiting period / undo window.** The app waits a set time (e.g. 24–48 hours),
  or requires the "removed" state to hold across several successful check-ins,
  before it tears down — so an accidental removal can be undone by re-adding the
  computer within that window. (You choose the length, or choose none.)
- **The parent is told.** The computer reports that it removed itself, so you see
  it happened in the app rather than it vanishing silently.
- **Offline safety.** If the PC is offline when you remove it, nothing happens until
  it next confirms the removal with the server — not on mere inability to reach it.

## Size of the change

Small and contained. It reuses the existing, already-hardened removal path
(`setup::take_off`) and the existing supervision signal (`looked_after`). The only
new code is in the service/agent's running loop: notice the confirmed
supervised → removed transition (plus whatever waiting period you choose) and then
call the existing teardown. **No change to how the app authenticates or decides who
supervises.**

## Decision requested

Please pick one:

- [ ] **Approve** as described.
- [ ] **Approve with a waiting/undo window** of ______ (and tell me the length).
- [ ] **Reject** — keep removal as the manual two-step it is today.

If approved, the actual code change would still come to you as a normal release
for review, the same as any other change.
