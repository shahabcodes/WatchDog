const { onDocumentCreated, onDocumentDeleted, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { HttpsError } = require("firebase-functions/v2/https");
// onCall with a diagnostics record per call (trace.js).
const { onCall } = require("./trace");
const { setGlobalOptions } = require("firebase-functions/v2");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { getStorage } = require("firebase-admin/storage");

initializeApp();
setGlobalOptions({ region: "us-central1", maxInstances: 10 });

const db = getFirestore();
const pairing = require("./pairing");
const kids = require("./kids");
const pairingInternal = pairing._internal;
const monitorInternal = require("./monitor")._internal;

// Child-supplied text going into a push: one line, no links, at most [max]
// characters (lib/text.js, unit-tested).
const { clip } = require("./lib/text");
const { drawsOwnAlerts, permissionMessage } = require("./lib/push");
// Whether a child's device is a computer, as it says itself (lib/device.js).
const devices = require("./lib/device");
const guardOf = (child) => (child && child.device && child.device.guard) || {};
/**
 * Whether one more push of [kind] for [childId] fits this hour's budget. Pushes
 * are caused by the child's own writes, so a tampered phone can't flood parents.
 */
async function pushAllowed(kind, childId, max) {
  try {
    await pairingInternal.rateLimit(`push_${kind}_${childId}`, max);
    return true;
  } catch (e) {
    console.warn(`push budget used up: ${kind} ${childId}`);
    return false;
  }
}
const STORAGE_BUCKET = "watch-dog-13d09.firebasestorage.app";
// Reconnect is for a phone where Shield was reinstalled, so the old install must
// have gone quiet: a phone that checked in this recently is still running Shield.
const RECONNECT_QUIET_MS = 10 * 60 * 1000;
// Events older than this (e.g. recorded offline, synced late) are recorded in
// history but don't trigger a push — the alert would be stale/misleading.
const STALE_EVENT_MS = 3 * 60 * 1000;
// Screenshot requests this close together share one capture (one push, one shot):
// two parents tapping at once. It was 10 s, which swallowed a parent's own second
// screenshot taken soon after the first (Watch Dog then timed out).
const SCREENSHOT_REPEAT_MS = 3 * 1000;

/**
 * When a screenshot doc is deleted (the parent downloaded it locally), delete the
 * backing Storage object too, so nothing is kept server-side. Runs with admin
 * privileges, independent of client Storage rules.
 *
 * Firestore trigger: children/{childId}/screenshots/{shotId}
 */
exports.cleanupScreenshot = onDocumentDeleted(
  "children/{childId}/screenshots/{shotId}",
  async (event) => {
    const data = (event.data && event.data.data()) || {};
    // The doc is client-written, so only ever delete inside this child's own
    // screenshots folder: a crafted storagePath must not reach other objects.
    const prefix = `screenshots/${event.params.childId}/`;
    let path = String(data.storagePath || "").replace(/^\/+/, "");
    if (!path.startsWith(prefix) || path.includes("..") || path.slice(prefix.length).includes("/")) {
      const millis = Number(data.capturedAtMillis);
      if (!Number.isSafeInteger(millis) || millis <= 0) return;
      path = `${prefix}${millis}.png`;
    }
    try {
      await getStorage().bucket(STORAGE_BUCKET).file(path).delete({ ignoreNotFound: true });
    } catch (e) {
      // Best-effort; object may already be gone.
    }
  },
);

/**
 * When the child reports a geofence enter/exit event, push a notification to
 * every linked parent's devices — honouring each place's enter/exit setting.
 *
 * Firestore trigger: children/{childId}/geofenceEvents/{eventId}
 */
exports.notifyGeofenceEvent = onDocumentCreated(
  "children/{childId}/geofenceEvents/{eventId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    const childId = event.params.childId;
    const transition = data.transition === "EXIT" ? "EXIT" : "ENTER";
    const geofenceId = data.geofenceId || "";
    const eventId = event.params.eventId;

    // Skip the push for a stale event — e.g. a transition the child recorded
    // while offline that only synced later. It still lands in the in-app history
    // (this function doesn't touch the doc) and the trail shows on the map; we
    // just don't send a late, misleading "arrived/left" notification now.
    const occurredMs = Number(data.timestampMillis) || 0;
    if (occurredMs && Date.now() - occurredMs > STALE_EVENT_MS) return;
    if (!(await pushAllowed("geofence", childId, 60))) return;

    // Child doc → linked parents + child name.
    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName =
      clip(kids._internal.displayName(child, "Your child"), 60, "Your child");

    // Geofence → honour its trigger (ENTER / EXIT / ENTER_EXIT) and active flag.
    // These stay plaintext; the place name/coordinates are E2E-encrypted, so this
    // function can't read them — the push is sent DATA-ONLY and the parent app
    // decrypts the event to build the notification text on-device.
    if (geofenceId) {
      const gfSnap = await db.doc(`children/${childId}/geofences/${geofenceId}`).get();
      if (gfSnap.exists) {
        const gf = gfSnap.data() || {};
        if (gf.active === false) return;
        const trig = gf.trigger || "ENTER_EXIT";
        if (trig === "ENTER" && transition !== "ENTER") return;
        if (trig === "EXIT" && transition !== "EXIT") return;
      }
    }

    // Gather FCM tokens across all linked parents.
    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    const message = {
      tokens: tokenDocs.map((t) => t.token),
      // Data-only (no `notification`) so the app's handler always runs — including
      // in the background — and can decrypt the place name before showing it.
      data: {
        type: "geofence",
        childId,
        geofenceId,
        eventId,
        transition,
        childName,
      },
      android: { priority: "high" },
    };

    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, event.params.childId);

    // Prune tokens that are no longer valid.
    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          const t = tokenDocs[i];
          deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  }
);

/**
 * When the child's phone sends a message home ("I'm here", ..., or "I need
 * help"), push the linked parents at once. The message is one of six fixed
 * kinds with no free text, so the push carries only the kind; Okiddo writes the
 * words itself. An hourly budget stops a tampered phone flooding parents; help
 * has its own, so ordinary messages can never use it up.
 *
 * Firestore trigger: children/{childId}/messages/{messageId}
 */
const MESSAGE_KINDS = ["HERE", "ON_MY_WAY", "CALL_ME", "PICK_ME_UP", "HOMEWORK_DONE", "HELP"];
exports.notifyChildMessage = onDocumentCreated(
  "children/{childId}/messages/{messageId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    const kind = MESSAGE_KINDS.includes(data.kind) ? data.kind : "";
    if (!kind) return;
    const childId = event.params.childId;
    // A message that only synced later is kept for the Inbox but not pushed.
    const sentMs = Number(data.createdAtMillis) || 0;
    if (sentMs && Date.now() - sentMs > STALE_EVENT_MS) return;
    const help = kind === "HELP";
    if (!(await pushAllowed(help ? "help" : "message", childId, help ? 10 : 30))) return;

    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName = clip(kids._internal.displayName(child, "Your child"), 60, "Your child");

    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    // Data-only, so Okiddo builds the notification (and rings for help) itself.
    const resp = await getMessaging().sendEachForMulticast({
      tokens: tokenDocs.map((t) => t.token),
      data: { type: help ? "help" : "message", childId, messageId: event.params.messageId, kind, childName },
      android: { priority: "high" },
    });
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `notifyChildMessage sent=${resp.successCount} failed=${resp.failureCount}`, childId);

    const deletions = [];
    resp.responses.forEach((r, i) => {
      const code = !r.success && r.error && r.error.code;
      if (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-argument") {
        const t = tokenDocs[i];
        deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
      }
    });
    await Promise.all(deletions);
  },
);

/**
 * When Shield records that the child tried to open a blocked app, push the
 * linked parents. Which app (and why it was blocked) is E2E-encrypted in the
 * event, so this function never sees it: the push is DATA-ONLY and content-free,
 * and Watch Dog decrypts the event on-device to build the notification. Shield
 * already throttles to one event per app per 10 minutes; the hourly budget here
 * stops a tampered phone flooding parents.
 *
 * Firestore trigger: children/{childId}/blockAttempts/{eventId}
 */
exports.notifyBlockAttempt = onDocumentCreated(
  "children/{childId}/blockAttempts/{eventId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    const childId = event.params.childId;
    const eventId = event.params.eventId;

    // An attempt recorded offline and synced late stays in the collection, but
    // a push now would be stale.
    const occurredMs = Number(data.atMillis) || 0;
    if (occurredMs && Date.now() - occurredMs > STALE_EVENT_MS) return;
    if (!(await monitorInternal.alertSwitches(childId)).blockedApps) return;
    if (!(await pushAllowed("blockAttempt", childId, 30))) return;

    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName = clip(kids._internal.displayName(child, "Your child"), 60, "Your child");

    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    const message = {
      tokens: tokenDocs.map((t) => t.token),
      // No app name or reason: only where to find the sealed event.
      data: { type: "blockAttempt", childId, eventId, childName },
      android: { priority: "high" },
    };

    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, event.params.childId);

    // Prune tokens that are no longer valid.
    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          const t = tokenDocs[i];
          deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  },
);

/**
 * A browser on the child's PC looked up a proxy or anonymiser. Push every linked
 * parent. The host and browser are sealed in the doc; the plaintext `kind` word
 * (proxy/anonymizer) is all the server sees, and all the push names.
 *
 * Firestore trigger: children/{childId}/siteAlerts/{alertId}
 */
const SITE_ALARM_KINDS = ["proxy", "anonymizer"];
exports.notifySiteAlarm = onDocumentCreated(
  "children/{childId}/siteAlerts/{alertId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    const childId = event.params.childId;
    const alertId = event.params.alertId;
    if (!SITE_ALARM_KINDS.includes(data.kind)) return;

    const occurredMs = Number(data.atMillis) || 0;
    if (occurredMs && Date.now() - occurredMs > STALE_EVENT_MS) return;
    if (!(await monitorInternal.alertSwitches(childId)).suspiciousSites) return;
    if (!(await pushAllowed("siteAlarm", childId, 20))) return;

    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName = clip(kids._internal.displayName(child, "Your child"), 60, "Your child");

    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    const message = {
      tokens: tokenDocs.map((t) => t.token),
      // No host or browser: only where to find the sealed detail, plus the kind
      // word, so the phone draws the alert with the site it decrypts locally.
      data: { type: "siteAlarm", childId, alertId, childName, kind: String(data.kind) },
      android: { priority: "high" },
    };

    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, childId);

    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          const t = tokenDocs[i];
          deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  },
);

/**
 * The child added a restriction on their own phone in Shield (it can only make
 * the rules stricter; only a parent removes it). Push every linked parent. Which
 * app it's about is sealed, so the alert names only the kind.
 *
 * Firestore trigger: children/{childId}/childLocks/{lockId}
 */
const CHILD_LOCK_TEXT = {
  APP_BLOCK: "blocked an app",
  APP_LIMIT: "added a time limit to an app",
  APP_HOURS: "blocked an app at set hours",
  APP_ALLOWED_HOURS: "allowed an app only at set hours",
  APP_SUPERVISE: "asked you to supervise an app",
  QUIET_TIME: "added a Bedtime, School or quiet time",
  INSTALL_BLOCK: "blocked installing an app",
  INSTALL_ALL: "blocked all sideloaded installs",
  PROTECTION: "turned on a protection",
};
exports.notifyChildLock = onDocumentCreated(
  "children/{childId}/childLocks/{lockId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    const childId = event.params.childId;
    const what = CHILD_LOCK_TEXT[data.kind];
    if (!what) return;
    const createdMs = Number(data.createdAtMillis) || 0;
    if (createdMs && Date.now() - createdMs > STALE_EVENT_MS) return;
    if (!(await pushAllowed("childLock", childId, 20))) return;

    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName = clip(kids._internal.displayName(child, "Your child"), 60, "Your child");

    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    const message = {
      tokens: tokenDocs.map((t) => t.token),
      data: {
        type: "childLock",
        childId,
        title: `${childName} ${what}`,
        body: `They added it on their ${devices.wordOf(guardOf(child))} in Okiddo Kids. Tap to see it. Only you can remove it.`,
        // For the app to say it in its own language (older apps show title and body).
        kind: String(data.kind),
        childName,
        ...devices.extraOf(guardOf(child)),
      },
      android: { priority: "high" },
    };
    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, childId);

    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-argument") {
          const t = tokenDocs[i];
          deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  },
);

/**
 * When a parent requests a screenshot, send the child device a silent,
 * high-priority FCM data message so it captures immediately — even when dozing.
 * No notification is shown on the child; the data message wakes the app's
 * messaging service, which triggers the accessibility capture. The child's
 * Firestore listener remains as a fallback if the push is delayed/undelivered.
 *
 * Firestore trigger: children/{childId}/commands/screenshot
 */
/**
 * The child answered a ring ("I'm okay", or the volume/power button): Shield
 * marks the ring inactive. Tell the parents, so the ring has an answer.
 *
 * Firestore trigger: children/{childId}/live/ring
 */
exports.notifyRingAnswered = onDocumentWritten(
  "children/{childId}/live/ring",
  async (event) => {
    const before = event.data && event.data.before && event.data.before.data();
    const after = event.data && event.data.after && event.data.after.data();
    if (!before || !after || before.active !== true || after.active !== false) return;
    const childId = event.params.childId;
    if (!(await pushAllowed("ringAnswered", childId, 20))) return;
    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const name = clip(kids._internal.displayName(child, "Your child"), 60, "Your child");
    await pairingInternal.notifyParents(parents, `${name} stopped the ring`,
      `They tapped "I'm okay" or pressed a button on their ${devices.wordOf(guardOf(child))}.`,
      { kind: "ringStopped", childName: String(name), ...devices.extraOf(guardOf(child)) });
  },
);

exports.triggerScreenshot = onDocumentWritten(
  "children/{childId}/commands/screenshot",
  async (event) => {
    const after = event.data && event.data.after && event.data.after.data();
    if (!after) return;
    const nonce = Number(after.nonce) || 0;
    if (!nonce) return;
    // Only act on fresh requests (ignore backfills / replays).
    if (Date.now() - nonce > 2 * 60 * 1000) return;
    const childId = event.params.childId;
    // A second request within a few seconds of the last one (double tap, a second
    // parent phone) rides on the capture already under way: no second push.
    const before = event.data.before && event.data.before.data();
    const prevNonce = before ? Number(before.nonce) || 0 : 0;
    if (prevNonce && nonce > prevNonce && nonce - prevNonce < SCREENSHOT_REPEAT_MS) {
      await require("./trace").serverDiag("INFO", "push",
        `triggerScreenshot skipped repeat ${Math.round((nonce - prevNonce) / 1000)}s after the last`, childId);
      return;
    }

    // The child registers its token under its own user id (uid === childId).
    const toks = await db.collection(`users/${childId}/fcmTokens`).get();
    const tokens = toks.docs.map((d) => d.id);
    if (tokens.length === 0) return;

    const message = {
      tokens,
      // Data-only (no `notification`) → silent; the app handles it.
      data: { type: "screenshot", nonce: String(nonce) },
      android: { priority: "high" },
    };
    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, event.params.childId);

    // Prune tokens that are no longer valid.
    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          deletions.push(db.doc(`users/${childId}/fcmTokens/${tokens[i]}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  },
);

/**
 * When a parent requests a missing permission, push a tap-to-fix notification to
 * the child so they can open the right settings screen and grant it.
 *
 * Firestore trigger: children/{childId}/commands/permissionRequest
 */
exports.triggerPermissionRequest = onDocumentWritten(
  "children/{childId}/commands/permissionRequest",
  async (event) => {
    const after = event.data && event.data.after && event.data.after.data();
    if (!after) return;
    const nonce = Number(after.nonce) || 0;
    if (!nonce || Date.now() - nonce > 10 * 60 * 1000) return;
    const permission = String(after.permission || "");
    if (!permission) return;

    const childId = event.params.childId;
    const toks = await db.collection(`users/${childId}/fcmTokens`).get();
    const tokens = toks.docs.map((d) => d.id);
    if (tokens.length === 0) return;

    const labels = {
      location: "location access",
      accessibility: "the accessibility service",
      admin: "uninstall protection",
      usageAccess: "usage access",
      notifications: "notifications",
      battery: "unrestricted battery",
      fullScreenAlarm: "the full-screen alarm",
      storage: "file access (to block app installs)",
    };
    const label = labels[permission] || "a permission";

    // An Okiddo Kids that reports its build (device.guard.ver) draws this alert
    // itself, in its own language, from the data message. Older ones need the
    // ready-made English notification.
    const childSnap = await db.doc(`children/${childId}`).get().catch(() => null);
    const message = permissionMessage(tokens, permission, label, drawsOwnAlerts(childSnap && childSnap.data()));
    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, event.params.childId);

    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          deletions.push(db.doc(`users/${childId}/fcmTokens/${tokens[i]}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  },
);

/**
 * When a newly installed app is held for review (supervised; older Shield
 * versions block it instead), push a review prompt to the
 * linked parents.
 *
 * Firestore trigger: children/{childId}/pendingApps/{pkg}
 */
exports.notifyNewApp = onDocumentCreated(
  "children/{childId}/pendingApps/{pkg}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    const childId = event.params.childId;
    const label = clip(data.label, 60, "An app");
    if (!(await pushAllowed("newApp", childId, 30))) return;

    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName =
      clip(kids._internal.displayName(child, "your child"), 60, "your child");

    const title = `New app on ${childName}'s ${devices.wordOf(guardOf(child))}`;
    const body = `${label} was just installed. It's supervised (a screenshot a minute) until you decide. Tap to review it.`;

    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    const message = {
      tokens: tokenDocs.map((t) => t.token),
      // Data-only: Watch Dog draws it, so it can clear it once the app is reviewed.
      // childName and label: for the app to say it in its own language.
      data: { type: "newApp", childId, package: event.params.pkg, title, body, childName, label, ...devices.extraOf(guardOf(child)) },
      android: { priority: "high" },
    };
    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, event.params.childId);

    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          const t = tokenDocs[i];
          deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  }
);

/**
 * When the child sends an "ask" (more time, unlock an app, use in school, extend
 * bedtime), push every linked parent so they can approve it or say not now.
 *
 * Firestore trigger: children/{childId}/requests/{requestId}
 */
/**
 * An ask stopped waiting: answered (by any parent, from any phone, the app, a
 * notification or a widget) or withdrawn by the child. Tell every parent phone,
 * so the ask's notification and widget entry go everywhere, not only on the
 * phone that answered. Data-only: nothing is shown.
 *
 * Firestore trigger: children/{childId}/requests/{requestId}
 */
/**
 * A new app was reviewed (allowed or blocked): its "New app" notification goes
 * from every parent phone. Data-only.
 *
 * Firestore trigger: children/{childId}/pendingApps/{pkg}
 */
exports.notifyNewAppDone = onDocumentDeleted(
  "children/{childId}/pendingApps/{pkg}",
  async (event) => {
    const childId = event.params.childId;
    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const parents = Array.isArray(childSnap.get("linkedParents")) ? childSnap.get("linkedParents") : [];
    const tokens = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokens.push(d.id));
    }
    if (tokens.length === 0) return;
    await getMessaging().sendEachForMulticast({
      tokens,
      data: { type: "newAppDone", childId, package: event.params.pkg },
      android: { priority: "high" },
    });
  },
);

exports.notifyRequestDone = onDocumentWritten(
  "children/{childId}/requests/{requestId}",
  async (event) => {
    const before = event.data && event.data.before && event.data.before.data();
    const after = event.data && event.data.after && event.data.after.data();
    if (!before || (before.status || "PENDING") !== "PENDING") return;
    if (after && (after.status || "PENDING") === "PENDING") return;
    const childId = event.params.childId;
    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const parents = Array.isArray(childSnap.get("linkedParents")) ? childSnap.get("linkedParents") : [];
    const tokens = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokens.push(d.id));
    }
    if (tokens.length === 0) return;
    const resp = await getMessaging().sendEachForMulticast({
      tokens,
      data: {
        type: "requestDone",
        childId,
        requestId: event.params.requestId,
        appPackage: typeof before.appPackage === "string" ? before.appPackage : "",
      },
      android: { priority: "high" },
    });
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `notifyRequestDone sent=${resp.successCount} failed=${resp.failureCount}`, childId);
  },
);

exports.notifyChildRequest = onDocumentCreated(
  "children/{childId}/requests/{requestId}",
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const data = snap.data() || {};
    if ((data.status || "PENDING") !== "PENDING") return;
    const childId = event.params.childId;
    const appLabel = clip(data.appLabel, 60, "an app");
    const minutes = Number(data.minutes) || 0;
    if (!(await pushAllowed("request", childId, 20))) return;

    const childSnap = await db.doc(`children/${childId}`).get();
    if (!childSnap.exists) return;
    const child = childSnap.data() || {};
    const parents = Array.isArray(child.linkedParents) ? child.linkedParents : [];
    if (parents.length === 0) return;
    const childName = clip(kids._internal.displayName(child, "Your child"), 60, "Your child");

    // App first ("YouTube · Leo"), the ask as the text, so a long name can't hide
    // the app. Watch Dog builds the same from the fields below; this is the
    // fallback for older app versions.
    const hasApp = appLabel !== "an app" && data.kind !== "EXTEND_BEDTIME";
    const title = hasApp ? `${appLabel} · ${childName}` : childName;
    let body;
    switch (data.kind) {
      case "UNLOCK_APP": body = hasApp ? "Asks to unlock it" : "Asks to unlock an app"; break;
      case "USE_IN_SCHOOL": body = hasApp ? "Asks to use it during school" : "Asks to use an app during school"; break;
      case "SUPERVISED_ACCESS": body = hasApp ? "Asks to use it with supervision" : "Asks to use an app with supervision"; break;
      case "LIFT_HOURS": body = hasApp ? "Asks to remove its set hours" : "Asks to remove an app's set hours"; break;
      case "ALLOW_INSTALL":
        body = hasApp ? "Asks to install it from outside the Play Store" : "Asks to install an app from outside the Play Store";
        break;
      case "EXTEND_BEDTIME": body = minutes > 0 ? `Asks to stay up ${minutes} more minutes` : "Asks to stay up later"; break;
      default:
        body = minutes <= 0 ? (hasApp ? "Asks for more time on it" : "Asks for more time on all apps")
          : hasApp ? `Asks for ${minutes} more minutes on it` : `Asks for ${minutes} more minutes on all apps`;
    }
    // Only a plain package name goes in the push (it opens that app's rule sheet).
    const appPackage = typeof data.appPackage === "string" && /^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$/.test(data.appPackage) &&
      data.appPackage.length <= 200 ? data.appPackage : "";

    const tokenDocs = [];
    for (const parentId of parents) {
      const toks = await db.collection(`users/${parentId}/fcmTokens`).get();
      toks.forEach((d) => tokenDocs.push({ parentId, token: d.id }));
    }
    if (tokenDocs.length === 0) return;

    // Data-only so the parent app always builds the notification itself (with
    // Approve / Not now action buttons). A top-level `notification` payload would
    // make the system tray show it silently while backgrounded, skipping our
    // onMessageReceived and dropping the action buttons.
    const message = {
      tokens: tokenDocs.map((t) => t.token),
      data: {
        type: "request",
        childId,
        requestId: event.params.requestId,
        title,
        body,
        childName,
        kind: data.kind || "MORE_TIME",
        appLabel,
        appPackage,
        minutes: String(minutes),
        // The child has several phones: Watch Dog adds which one asked.
        multiPhone: child.kid && Array.isArray(child.kid.phones) && child.kid.phones.length > 1 ? "1" : "",
      },
      android: { priority: "high" },
    };
    const resp = await getMessaging().sendEachForMulticast(message);
    await require("./trace").serverDiag(resp.failureCount ? "WARN" : "INFO", "push",
      `${process.env.FUNCTION_TARGET || "push"} sent=${resp.successCount} failed=${resp.failureCount}`, event.params.childId);

    const deletions = [];
    resp.responses.forEach((r, i) => {
      if (!r.success) {
        const code = r.error && r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-argument"
        ) {
          const t = tokenDocs[i];
          deletions.push(db.doc(`users/${t.parentId}/fcmTokens/${t.token}`).delete());
        }
      }
    });
    await Promise.all(deletions);
  }
);

// Two-factor backup codes (generate / status / redeem). See mfaBackupCodes.js.
const mfaBackupCodes = require("./mfaBackupCodes");
exports.generateMfaBackupCodes = mfaBackupCodes.generateMfaBackupCodes;
exports.getMfaBackupCodeStatus = mfaBackupCodes.getMfaBackupCodeStatus;
exports.redeemMfaBackupCode = mfaBackupCodes.redeemMfaBackupCode;

// Pairing: server-issued single-use codes + approval on the child's phone.
exports.startPairing = pairing.startPairing;
exports.linkChild = pairing.linkChild;
exports.respondToParentRequest = pairing.respondToParentRequest;
exports.unlinkChild = pairing.unlinkChild;

// Tamper alerts: protections switched off, or the phone stops checking in.
const monitor = require("./monitor");
exports.watchChildGuard = monitor.watchChildGuard;
exports.checkStaleChildren = monitor.checkStaleChildren;

// Removal PIN checked on the server (hash in server-only pinSecrets).
const pin = require("./pin");
exports.setRemovalPin = pin.setRemovalPin;
exports.migratePin = pin.migratePin;
exports.verifyRemovalPin = pin.verifyRemovalPin;
exports.linkedParentInfo = pairing.linkedParentInfo;
// Deleting an account and its data (account.js).
exports.deleteAccount = require("./account").makeDeleteAccount(STORAGE_BUCKET);

// One child with several phones (kids.js).
exports.mergeChildren = kids.mergeChildren;
exports.unmergeChild = kids.unmergeChild;
exports.renameChild = kids.renameChild;
exports.requestParentRemoval = pairing.requestParentRemoval;
exports.respondToParentRemoval = pairing.respondToParentRemoval;

// ---- Restore a reinstalled Shield as the SAME child ----------------------------
//
// Encrypted data is bound to the child's id and key, so a reinstalled phone takes
// over the old child record instead of moving the data: a linked parent scans the
// new install's code, the server issues a one-time sign-in for the old child id,
// and the parent's Watch Dog hands the old data key to the new install.

const RESTORE_TTL_MS = 55 * 60 * 1000;
const RESTORE_WAIT_MS = 30 * 60 * 1000;

/**
 * Data: { oldChildId, newChildId, code }. Caller: a parent linked to oldChildId,
 * holding the fresh code shown on the reinstalled phone (newChildId, unsupervised).
 * Returns { ok }.
 */
exports.restoreChild = onCall(async (request) => {
  const parentId = request.auth && request.auth.uid;
  if (!parentId) throw new HttpsError("unauthenticated", "Sign in required.", { reason: "auth.signIn" });
  if (pairingInternal.isAnonymous(request.auth)) {
    throw new HttpsError("permission-denied", "Sign in with your parent account.", { reason: "auth.parentAccount" });
  }
  const data = request.data || {};
  const oldChildId = pairingInternal.requireId(data.oldChildId, "child");
  const newChildId = pairingInternal.requireId(data.newChildId, "device");
  if (oldChildId === newChildId) throw new HttpsError("invalid-argument", "This phone is already that child.", { reason: "restore.samePhone" });
  await pairingInternal.rateLimit(`restore_${parentId}`, 10);

  const [oldSnap, newSnap] = await Promise.all([
    db.doc(`children/${oldChildId}`).get(), db.doc(`children/${newChildId}`).get(),
  ]);
  if (!oldSnap.exists) throw new HttpsError("not-found", "The original child was not found.", { reason: "restore.childNotFound" });
  if (!newSnap.exists) throw new HttpsError("not-found", "The reinstalled phone was not found.", { reason: "restore.phoneNotFound" });
  const parents = oldSnap.get("linkedParents") || [];
  if (!parents.includes(parentId)) throw new HttpsError("permission-denied", "You are not linked to this child.", { reason: "child.notLinked" });
  if ((newSnap.get("linkedParents") || []).length > 0) {
    throw new HttpsError("failed-precondition", "That phone is already set up with a family and can't be restored.",
      { reason: "restore.alreadySetUp" });
  }
  // The old install must have stopped checking in (Shield was removed from it).
  const monitor = await db.doc(`childMonitor/${oldChildId}`).get();
  const lastBeat = monitor.exists && monitor.get("lastHeartbeatAt");
  if (lastBeat && Date.now() - lastBeat.toMillis() < RECONNECT_QUIET_MS) {
    throw new HttpsError(
      "failed-precondition",
      "Okiddo Kids is still running on the original phone. Restore is only for a phone where Okiddo Kids was " +
        "reinstalled. If you just reinstalled it, wait 10 minutes and try again.",
      { reason: "restore.stillRunning" },
    );
  }
  if (!(await pairingInternal.consumeInviteFor(newChildId, data.code))) {
    throw new HttpsError("permission-denied", "That code is wrong or has expired. Scan the code on the phone again.",
      { reason: "restore.codeWrong" });
  }

  const childName = (oldSnap.get("profile") || {}).name || "your child";
  const email = request.auth.token.email || "A parent";
  const others = parents.filter((p) => p !== parentId);
  if (others.length === 0) {
    await issueRestore(oldChildId, newChildId, parentId);
    await pairingInternal.notifyParents(
      parents,
      `${childName}'s Okiddo Kids was restored`,
      `${email} restored ${childName} on a phone where Okiddo Kids was reinstalled.`,
      { kind: "restored", childName: String(childName), email: String(email) },
    ).catch((e) => console.error("restore notify", e));
    return { ok: true };
  }
  // Another parent supervises this child too: the restore waits, so they can stop
  // it if they didn't expect it (it hands the child's account to a new phone).
  const readyAt = Date.now() + RESTORE_WAIT_MS;
  await db.doc(`pendingRestores/${oldChildId}`).set({
    newChildId, parentId, email, readyAt: Timestamp.fromMillis(readyAt), createdAt: Timestamp.now(),
  });
  await pairingInternal.notifyParents(
    parents,
    `${childName}'s Okiddo Kids will be restored in 30 minutes`,
    `${email} is restoring ${childName} on a phone where Okiddo Kids was reinstalled. ` +
      "If you didn't expect this, cancel it in Okiddo → Manage children.",
    { kind: "restorePending", childName: String(childName), email: String(email), minutes: "30" },
  ).catch((e) => console.error("restore notify", e));
  return { ok: true, pendingUntilMillis: readyAt };
});

/**
 * Hands the child's account to the reinstalled phone: a one-time sign-in only that
 * install can read, and a mark on the child so supervision changes are held back
 * for a day (a restored phone can't at once remove or add parents).
 */
async function issueRestore(oldChildId, newChildId, parentId) {
  const { getAuth } = require("firebase-admin/auth");
  const token = await getAuth().createCustomToken(oldChildId, { restoredFrom: newChildId });
  await db.doc(`restoreTokens/${newChildId}`).set({
    token,
    oldChildId,
    parentId,
    // A custom token works for an hour.
    expiresAt: Timestamp.fromMillis(Date.now() + RESTORE_TTL_MS),
  });
  await db.doc(`children/${oldChildId}`).update({ restoredAt: Timestamp.now() });
}

/** Every 5 minutes: restores whose waiting time is over and nobody cancelled. */
exports.issuePendingRestores = onSchedule("every 5 minutes", async () => {
  const due = await db.collection("pendingRestores").where("readyAt", "<=", Timestamp.now()).get();
  for (const doc of due.docs) {
    const { newChildId, parentId } = doc.data();
    const oldChildId = doc.id;
    await doc.ref.delete();
    try {
      const [o, n] = await Promise.all([db.doc(`children/${oldChildId}`).get(), db.doc(`children/${newChildId}`).get()]);
      const parents = (o.exists && o.get("linkedParents")) || [];
      if (!parents.includes(parentId) || !n.exists || ((n.get("linkedParents") || []).length > 0)) continue;
      await issueRestore(oldChildId, newChildId, parentId);
      const childName = (o.get("profile") || {}).name || "your child";
      await pairingInternal.notifyParents(parents, `${childName}'s Okiddo Kids was restored`,
        `${childName} was restored on the reinstalled phone.`,
        { kind: "restoreDone", childName: String(childName) }).catch(() => {});
    } catch (e) {
      console.error("issuePendingRestores", oldChildId, e);
    }
  }
});

/** Any parent of the child stops a waiting restore. Data: { childId }. */
exports.cancelRestore = onCall(async (request) => {
  const uid = request.auth && request.auth.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.", { reason: "auth.signIn" });
  const childId = pairingInternal.requireId((request.data || {}).childId, "child");
  const child = await db.doc(`children/${childId}`).get();
  const parents = (child.exists && child.get("linkedParents")) || [];
  if (!parents.includes(uid)) throw new HttpsError("permission-denied", "You are not linked to this child.", { reason: "child.notLinked" });
  const ref = db.doc(`pendingRestores/${childId}`);
  if (!(await ref.get()).exists) return { ok: true, cancelled: false };
  await ref.delete();
  const childName = (child.get("profile") || {}).name || "your child";
  await pairingInternal.notifyParents(parents, `Restore of ${childName} cancelled`,
    `${request.auth.token.email || "A parent"} cancelled the restore of ${childName}.`,
    { kind: "restoreCancelled", childName: String(childName), email: String(request.auth.token.email || "A parent") },
  ).catch(() => {});
  return { ok: true, cancelled: true };
});

/**
 * Called by the reinstalled phone once it has signed in as the old child: removes
 * the temporary install record and its account. Data: { tempChildId }.
 */
exports.completeRestore = onCall(async (request) => {
  const childId = request.auth && request.auth.uid;
  if (!childId) throw new HttpsError("unauthenticated", "Sign in required.", { reason: "auth.signIn" });
  const tempId = pairingInternal.requireId((request.data || {}).tempChildId, "device");
  const ref = db.doc(`restoreTokens/${tempId}`);
  const snap = await ref.get();
  if (!snap.exists || snap.get("oldChildId") !== childId) {
    throw new HttpsError("permission-denied", "Nothing to finish.", { reason: "restore.nothingToFinish" });
  }
  await ref.delete();
  const tempRef = db.doc(`children/${tempId}`);
  const temp = await tempRef.get();
  if (temp.exists && (temp.get("linkedParents") || []).length === 0) await db.recursiveDelete(tempRef);
  await db.doc(`publicKeys/${tempId}`).delete().catch(() => {});
  const invites = await db.collection("pairingInvites").where("childId", "==", tempId).get();
  await Promise.all(invites.docs.map((d) => d.ref.delete()));
  const { getAuth } = require("firebase-admin/auth");
  await getAuth().deleteUser(tempId).catch(() => {});
  return { ok: true };
});

// ---- Diagnostics viewer -------------------------------------------------------

/**
 * Diagnostics for one account: the caller's own (all their phones) or a child
 * they supervise, newest first. App events and the server's events about that
 * account share one timeline. Data: { uid?, sinceMillis?, limit? }.
 */
exports.readDiagnostics = onCall(async (request) => {
  const caller = request.auth && request.auth.uid;
  if (!caller) throw new HttpsError("unauthenticated", "Sign in required.", { reason: "auth.signIn" });
  const data = request.data || {};
  const target = data.uid ? pairingInternal.requireId(data.uid, "account") : caller;
  if (target !== caller) {
    const child = await db.doc(`children/${target}`).get();
    if (!child.exists || !(child.get("linkedParents") || []).includes(caller)) {
      throw new HttpsError("permission-denied", "You can only read your own or your children's diagnostics.",
        { reason: "diag.notAllowed" });
    }
  }
  const since = Math.max(Number(data.sinceMillis) || 0, Date.now() - 30 * 24 * 60 * 60 * 1000);
  const limit = Math.min(Math.max(Number(data.limit) || 300, 1), 1000);
  const snap = await db.collection("diagEvents")
    .where("uid", "==", target)
    .where("atMillis", ">=", since)
    .orderBy("atMillis", "desc")
    .limit(limit)
    .get();
  return {
    events: snap.docs.map((d) => {
      const e = d.data();
      return {
        atMillis: e.atMillis, level: e.level, tag: e.tag, message: e.message, exception: e.exception || "",
        app: e.app, version: e.version, model: e.model,
      };
    }),
  };
});
