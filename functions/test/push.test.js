// The fields added for the apps to say alerts and errors in their own language.
const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { HttpsError } = require("firebase-functions/v2/https");
const { drawsOwnAlerts, permissionMessage } = require("../lib/push");
const pairing = require("../pairing");

const source = (name) => fs.readFileSync(path.join(__dirname, "..", name), "utf8");
const SOURCES = ["index.js", "pairing.js", "monitor.js", "kids.js", "pin.js", "mfaBackupCodes.js", "account.js"];

// The apps keep copies of these lists: Okiddo's ServerWordsTest.kt (kinds), and the
// tables in parent-app .../messaging/ServerErrors.kt and child-app .../shield/ui/ServerErrors.kt
// (each with the reasons that app can meet). A new kind or reason needs words there too.
const ALERT_KINDS = [
  "appKeyChanged", "appOlder", "appUpdated", "appUpdatedRules", "computerOff", "noContact", "notProtected", "parentLinked",
  "phoneBack", "protectionChanged", "removalApproved", "removalDeclined", "removalRequested", "restoreCancelled",
  "restoreDone", "restorePending", "restored", "ringStopped", "travelling",
];
const ERROR_REASONS = [
  "EMAIL_NOT_VERIFIED", "account.reauth", "account.supervised", "auth.parentAccount", "auth.signIn",
  "child.notLinked", "diag.notAllowed", "input.invalid", "kids.childNotFound", "kids.differentParents",
  "kids.nameMissing", "kids.notLinkedAll", "kids.onePhoneNotFound", "kids.phoneNotFound", "kids.phoneNotLinked",
  "kids.pickTwo", "kids.tooMany", "mfa.checkFailed", "mfa.disabled", "mfa.fieldsMissing", "mfa.locked",
  "mfa.mismatch", "mfa.noCodes", "mfa.notOn", "mfa.notOnSignIn", "mfa.otherAccount", "mfa.reauth",
  "mfa.tooManyNow", "mfa.turnOffFailed", "mfa.wrong", "pairing.childGone", "pairing.codeLength",
  "pairing.codeWrong", "pairing.cooloffAdd", "pairing.cooloffRemove", "pairing.notAParent",
  "pairing.removalExpired", "pairing.removeSelf", "pairing.requestExpired", "pairing.requestGone",
  "pairing.setUpFirst", "pin.format", "pin.locked", "pin.none", "pin.notSetUp", "pin.wrong", "rate.hour",
  "restore.alreadySetUp", "restore.childNotFound", "restore.codeWrong", "restore.nothingToFinish",
  "restore.phoneNotFound", "restore.samePhone", "restore.stillRunning",
];

/** The quoted ids in the first value after each [key] (a plain id or a choice between ids). */
const found = (names, key) => {
  const out = new Set();
  for (const name of names) {
    for (const m of source(name).matchAll(new RegExp(`\\{\\s*${key}: ([^,}\\n]*)`, "g"))) {
      for (const id of m[1].matchAll(/"([\w.]+)"/g)) out.add(id[1]);
    }
  }
  return [...out].sort();
};

describe("permission request push", () => {
  it("knows an app that draws its own alerts by its reported build", () => {
    assert.equal(drawsOwnAlerts({ device: { guard: { ver: 406 } } }), true);
    for (const child of [undefined, null, {}, { device: {} }, { device: { guard: {} } },
      { device: { guard: { ver: 0 } } }, { device: { guard: { ver: "406" } } }, { device: { guard: { ver: NaN } } }]) {
      assert.equal(drawsOwnAlerts(child), false);
    }
  });
  it("is data-only for an app that draws it itself", () => {
    assert.deepEqual(permissionMessage(["t1"], "admin", "uninstall protection", true), {
      tokens: ["t1"],
      data: { type: "permission", permission: "admin" },
      android: { priority: "high" },
    });
  });
  it("stays exactly as before for older apps", () => {
    assert.deepEqual(permissionMessage(["t1", "t2"], "admin", "uninstall protection", false), {
      tokens: ["t1", "t2"],
      notification: {
        title: "Action needed",
        body: "Your family asked you to turn on uninstall protection. Tap to fix it.",
      },
      data: { type: "permission", permission: "admin" },
      android: { priority: "high", notification: { channelId: "permission_requests" } },
    });
  });
});

describe("alert kinds for the parent app", () => {
  it("every alert to parents names its kind", () => {
    const calls = ["index.js", "pairing.js", "monitor.js"]
      .flatMap((name) => source(name).split(/notifyParents\(/).slice(1).map((rest) => ({ name, rest })))
      .filter((c) => !c.rest.startsWith("parentIds, title, body"));
    assert.equal(calls.length, 14);
    for (const c of calls) {
      const args = c.rest.slice(0, c.rest.search(/\n\s*\)?;|\)\.catch|\)\);/));
      assert.match(args, /kind: |u\.extra/, `${c.name}: ${args.slice(0, 60)}`);
    }
  });
  it("sends only the kinds the app has words for", () => {
    const kinds = found(["index.js", "pairing.js", "monitor.js", "lib/update.js"], "kind");
    assert.deepEqual(kinds, ALERT_KINDS);
  });
  it("keeps the words older apps show, and adds the fields", () => {
    const text = source("pairing.js");
    assert.match(text, /async function notifyParents\(parentIds, title, body, extra = \{\}\)/);
    assert.match(text, /data: \{ title, body, \.\.\.extra \}/);
    const index = source("index.js");
    assert.match(index, /type: "childLock",\s+childId,\s+title: `\$\{childName\} \$\{what\}`,/);
    assert.match(index, /kind: String\(data\.kind\),\s+childName,/);
    assert.match(index, /data: \{ type: "newApp", childId, package: event\.params\.pkg, title, body, childName, label, \.\.\.devices\.extraOf/);
  });
});

describe("error reasons for the apps", () => {
  it("every error a function raises names its reason", () => {
    for (const name of SOURCES) {
      const calls = source(name).split(/new HttpsError\(/).slice(1);
      for (const rest of calls) {
        const call = rest.slice(0, rest.indexOf(";"));
        assert.match(call, /\{ reason: /, `${name}: ${call.slice(0, 80)}`);
      }
    }
  });
  it("uses only the reasons the apps have words for", () => {
    assert.deepEqual(found(SOURCES, "reason"), ERROR_REASONS);
  });
  it("carries the reason and its parameters, with the old code and message", () => {
    const { requireId } = pairing._internal;
    assert.throws(() => requireId("a/b", "child"), (e) => e instanceof HttpsError && e.code === "invalid-argument" &&
      e.message === "Invalid child." && e.details.reason === "input.invalid" && e.details.what === "child");
  });
});
