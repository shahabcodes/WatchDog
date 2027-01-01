

/** How long protections may be off before the first reminder (first-time setup). */
const SETUP_GRACE_MS = 15 * 60 * 1000;

// "your child" → "Your child"; zone offsets and labels (pure helpers, unit-tested).
const { capitalize } = require("./lib/text");
const { offsetMinutes, zoneLabel } = require("./lib/zone");
const { updateAlerts } = require("./lib/update");
const { STALE_MS, OFF_STALE_MS, isComputer, wordOf, extraOf, saidOff, isStale } = require("./lib/device");
/**
 * Tamper alerts. A parental-control app can't stop every way of switching it off
 * on a child's phone, so the parent must at least be told (each alert can be
 * switched off per child in Watch Dog → Protection → Alerts, settings/alerts):
 *
 *  - watchChildGuard: when Shield's plaintext `device.guard` flags (accessibility
 *    service, usage access, device admin) flip from on to off, push the parents.
 *    It also stamps each heartbeat with SERVER time in childMonitor/{childId}
 *    (server-only), so a child moving the phone's clock can't fake liveness.
 *    And it reports when Shield is updated, goes back to an older version, or
 *    is signed with a different key (lib/update.js).
 *  - checkStaleChildren: every 15 minutes, alert once when a supervised phone
 *    hasn't checked in for STALE_MS (off, no signal, or Shield removed; for a
 *    computer that said it was being switched off, only after OFF_STALE_MS), and once
 *    when the phone has been on a different time zone than the child's home zone
 *    for TZ_PROMPT_MS (travelling — the parent may want schedules to follow).
 */
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");
const { _internal: pairing } = require("./pairing");

const DAY_MS = 24 * 60 * 60 * 1000;
const TZ_PROMPT_MS = 2 * 60 * 60 * 1000;
// Each flag is true while that protection is intact; a true → false flip alerts.
const GUARD_LABELS = {
  accessibility: "app blocking (accessibility) was turned off",
  usageAccess: "screen-time tracking (usage access) was turned off",
  admin: "uninstall protection (device admin) was turned off",
  clockOk: "the date or time was changed by hand",
  gpsGenuine: "a fake-location (mock GPS) app is being used",
  adbOff: "USB debugging was turned on (a computer can then switch Okiddo Kids off)",
  parentKeysOk: "a parent's phone key changed and is waiting for approval on the child's phone (if that wasn't you, someone may have your Okiddo login)",
};

// Protections that stay off until someone turns them back on (the others are
// one-off events). While any is off, parents get a reminder once a day, also
// when it was never on (a true -> false flip is alerted straight away).
const PERSISTENT_GUARDS = {
  admin: "uninstall protection (device admin)",
  accessibility: "app blocking (accessibility)",
  usageAccess: "screen-time tracking (usage access)",
};
// On a computer there is no device admin: what keeps Okiddo Kids on it is that the
// child's Windows account is not an administrator. It counts whatever the parent set.
const COMPUTER_ADMIN_CHANGED = "the child's Windows account became an administrator, so Okiddo Kids can be removed";
const REMIND_MS = 24 * 60 * 60 * 1000;

// Which parent alert switch (settings/alerts) controls each guard flag.
const GUARD_SWITCH = {
  accessibility: "protectionOff",
  usageAccess: "protectionOff",
  admin: "protectionOff",
  clockOk: "clockChanged",
  gpsGenuine: "fakeGps",
  adbOff: "protectionOff",
  parentKeysOk: "protectionOff",
};

/** The child's alert switches (settings/alerts); every alert is on unless switched off. */
async function alertSwitches(childId) {
  const snap = await db().doc(`children/${childId}/settings/alerts`).get().catch(() => null);
  const d = (snap && snap.exists && snap.data()) || {};
  const on = (k) => d[k] !== false;
  return {
    protectionOff: on("protectionOff"),
    clockChanged: on("clockChanged"),
    fakeGps: on("fakeGps"),
    travel: on("travel"),
    noCheckIn: on("noCheckIn"),
    blockedApps: on("blockedApps"),
    suspiciousSites: on("suspiciousSites"),
  };
}

/** Whether the parent has uninstall protection switched on (settings/protection). */
async function uninstallWanted(childId) {
  const snap = await db().doc(`children/${childId}/settings/protection`).get().catch(() => null);
  return !!(snap && snap.exists && snap.get("uninstallBlocked") === true);
}

const db = () => getFirestore();

exports.watchChildGuard = onDocumentUpdated("children/{childId}", async (event) => {
  const before = (event.data && event.data.before && event.data.before.data()) || {};
  const after = (event.data && event.data.after && event.data.after.data()) || {};
  const parents = Array.isArray(after.linkedParents) ? after.linkedParents : [];
  if (parents.length === 0) return;
  const childId = event.params.childId;
  const childName = require("./kids")._internal.displayName(after, "your child");

  const beforeDevice = before.device || {};
  const afterDevice = after.device || {};
  const work = [];
  const beforeGuard = beforeDevice.guard || {};
  const afterGuard = afterDevice.guard || {};
  const computer = isComputer(afterGuard);
  const device = wordOf(afterGuard);
  const which = extraOf(afterGuard);
  // Protections switched off since the last report.
  // Shield drops device admin itself when the parent switches uninstall
  // protection off, so "admin" only counts while protection is wanted.
  const wantAdmin = afterGuard.admin === false && !computer ? await uninstallWanted(childId) : true;
  const flipped = Object.keys(GUARD_LABELS)
    .filter((k) => beforeGuard[k] === true && afterGuard[k] === false)
    .filter((k) => k !== "admin" || wantAdmin);

  // Liveness by server time, on every heartbeat.
  if (afterDevice.lastSeenMillis !== beforeDevice.lastSeenMillis) {
    const monitorRef = db().doc(`childMonitor/${childId}`);
    work.push((async () => {
      const prev = await monitorRef.get();
      const p = prev.exists ? prev.data() : {};
      if (p.staleAlerted === true && (await alertSwitches(childId)).noCheckIn) {
        await pairing.notifyParents(parents, `${capitalize(childName)}'s ${device} is back`,
          `Okiddo Kids on ${childName}'s ${device} is checking in again.`,
          { kind: "phoneBack", childName: String(childName), ...which });
      }
      // Time zone: the phone's zone vs the child's home zone (by current offset,
      // so two names for the same offset don't count as travelling).
      const guard = afterDevice.guard || {};
      const tz = typeof guard.tz === "string" ? guard.tz : "";
      const home = typeof guard.homeTz === "string" ? guard.homeTz : "";
      const tzOff = tz ? offsetMinutes(tz) : null;
      const homeOff = home ? offsetMinutes(home) : null;
      const away = tzOff !== null && homeOff !== null && tzOff !== homeOff;
      const sameAway = away && p.awayZone === tz;
      // Protections still off: remind once a day (straight away the first time).
      // A flip in this same report is already alerted below, so it isn't repeated.
      const missing = Object.keys(PERSISTENT_GUARDS)
        .filter((k) => afterGuard[k] === false)
        .filter((k) => k !== "admin" || wantAdmin);
      let protectionRemindedAt = missing.length > 0 ? (p.protectionRemindedAt || null) : null;
      const lastReminder = protectionRemindedAt ? protectionRemindedAt.toMillis() : 0;
      // Since when something has been off: the first reminder waits a while, so a
      // phone being set up right now (permissions not granted yet) isn't reported.
      const missingSince = missing.length > 0 ? (p.protectionMissingSince || Timestamp.now()) : null;
      const offLongEnough = missingSince !== null && Date.now() - missingSince.toMillis() >= SETUP_GRACE_MS;
      if (missing.length > 0 && offLongEnough && Date.now() - lastReminder >= REMIND_MS) {
        protectionRemindedAt = Timestamp.now();
        const alreadyAlerted = missing.every((k) => flipped.includes(k));
        if (!alreadyAlerted && (await alertSwitches(childId)).protectionOff) {
          await pairing.notifyParents(
            parents,
            `${capitalize(childName)}'s ${device} isn't fully protected`,
            computer ?
              `${capitalize(childName)}'s Windows account is an administrator, so Okiddo Kids can be removed. ` +
              "Make it a standard account in Windows Settings, and keep the administrator password to yourself." :
              `On ${childName}'s phone, ${missing.map((k) => PERSISTENT_GUARDS[k]).join(", ")} ` +
              `${missing.length === 1 ? "is" : "are"} off. Open Okiddo Kids on that phone → Protection setup to turn ` +
              `${missing.length === 1 ? "it" : "them"} on.`,
            { kind: "notProtected", childName: String(childName), guards: missing.join(","), ...which },
          );
        }
      }
      await monitorRef.set({
        protectionRemindedAt,
        protectionMissingSince: missingSince,
        lastHeartbeatAt: Timestamp.now(),
        staleAlerted: false,
        parents,
        childName,
        awayZone: away ? tz : null,
        homeZone: home || null,
        device,
        off: saidOff(afterGuard),
        awaySince: sameAway && p.awaySince ? p.awaySince : (away ? Timestamp.now() : null),
        tzPrompted: sameAway ? p.tzPrompted === true : false,
      });
    })());
  }

  const switches = flipped.length > 0 ? await alertSwitches(childId) : null;
  const turnedOff = flipped
    .filter((k) => switches[GUARD_SWITCH[k]])
    .map((k) => (computer && k === "admin" ? COMPUTER_ADMIN_CHANGED : GUARD_LABELS[k])
      .replace("the child's phone", `the child's ${device}`));
  if (turnedOff.length > 0) {
    work.push(pairing.notifyParents(
      parents,
      `Okiddo Kids protection changed on ${childName}'s ${device}`,
      `On ${childName}'s ${device}, ${turnedOff.join("; ")}. Open Okiddo to check.`,
      {
        kind: "protectionChanged",
        childName: String(childName),
        guards: flipped.filter((k) => switches[GUARD_SWITCH[k]]).join(","),
        ...which,
      },
    ));
  }
  // Shield updated, rolled back, or signed with another key (lib/update.js).
  const updates = updateAlerts(beforeGuard, afterGuard, childName);
  if (updates.length > 0 && (switches || await alertSwitches(childId)).protectionOff) {
    updates.forEach((u) => work.push(pairing.notifyParents(parents, u.title, u.body, u.extra)));
  }
  await Promise.all(work.map((p) => p.catch((e) => console.error("watchChildGuard", e))));
});

exports.checkStaleChildren = onSchedule("every 15 minutes", async () => {
  await promptTravellers().catch((e) => console.error("promptTravellers", e));
  const cutoff = Timestamp.fromMillis(Date.now() - STALE_MS);
  // Single-field query (no composite index needed); filter the flag here.
  const stale = await db().collection("childMonitor").where("lastHeartbeatAt", "<", cutoff).get();
  for (const doc of stale.docs) {
    if (doc.get("staleAlerted") === true) continue;
    const off = doc.get("off") === true;
    if (!isStale(Date.now() - doc.get("lastHeartbeatAt").toMillis(), off)) continue;
    const childSnap = await db().doc(`children/${doc.id}`).get();
    const parents = (childSnap.exists && childSnap.get("linkedParents")) || [];
    await doc.ref.update({ staleAlerted: true });
    if (parents.length === 0) continue;
    if (!(await alertSwitches(doc.id)).noCheckIn) continue;
    const childName = (childSnap.get("profile") || {}).name || "your child";
    const computer = doc.get("device") === "computer";
    const [title, body] = off ?
      [`${capitalize(childName)}'s computer hasn't been on for ${OFF_STALE_MS / DAY_MS} days`,
        "It said it was being switched off, and Okiddo Kids hasn't checked in since. If it is in use, " +
          "Okiddo Kids may have been removed."] :
      computer ?
        [`No contact with ${childName}'s computer`,
          `Okiddo Kids on ${childName}'s computer hasn't checked in for 3 hours, and it didn't say that it was being ` +
            "switched off. It may have lost power or its connection, or Okiddo Kids may have been stopped."] :
        [`No contact with ${childName}'s phone`,
          `Okiddo Kids on ${childName}'s phone hasn't checked in for 3 hours. It may be switched off or out of signal, ` +
            "or Okiddo Kids may have been removed."];
    await pairing.notifyParents(
      parents, title, body,
      { kind: off ? "computerOff" : "noContact", childName: String(childName), ...(computer ? { device: "computer" } : {}) },
    ).catch((e) => console.error("checkStaleChildren", e));
  }
});

/** Once per trip: the phone has been on another zone than home for TZ_PROMPT_MS. */
async function promptTravellers() {
  const cutoff = Timestamp.fromMillis(Date.now() - TZ_PROMPT_MS);
  const away = await db().collection("childMonitor").where("awaySince", "<", cutoff).get();
  for (const doc of away.docs) {
    const d = doc.data();
    if (d.tzPrompted === true || !d.awayZone) continue;
    await doc.ref.update({ tzPrompted: true });
    const childSnap = await db().doc(`children/${doc.id}`).get();
    const parents = (childSnap.exists && childSnap.get("linkedParents")) || [];
    if (parents.length === 0) continue;
    if (!(await alertSwitches(doc.id)).travel) continue;
    const childName = (childSnap.get("profile") || {}).name || "your child";
    await pairing.notifyParents(
      parents,
      `${capitalize(childName)}'s ${d.device === "computer" ? "computer" : "phone"} is on ${zoneLabel(d.awayZone)} time`,
      `Bedtime and other schedules still follow ${zoneLabel(d.homeZone)} time. ` +
        `If ${childName} is travelling, open Okiddo → Focus to switch them to ${zoneLabel(d.awayZone)}.`,
      { kind: "travelling", childName: String(childName), zone: zoneLabel(d.awayZone), homeZone: zoneLabel(d.homeZone),
        ...(d.device === "computer" ? { device: "computer" } : {}) },
    ).catch((e) => console.error("promptTravellers notify", e));
  }
}

// For index.js: the blocked-app alert honours the same per-child switches.
exports._internal = { alertSwitches };
