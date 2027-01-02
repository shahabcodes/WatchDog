// Firestore rules tests: each attack found in the 2026-10 review must be refused,
// and every legitimate write the apps make must still be allowed.
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, it } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, query, setDoc, updateDoc, where,
} from "firebase/firestore";

const CHILD = "child1";
const PARENT = "parent1";
const STRANGER = "stranger";

let env;
const as = (uid, provider = "password") =>
  env.authenticatedContext(uid, { firebase: { sign_in_provider: provider } }).firestore();
const child = () => as(CHILD, "anonymous");
const parent = () => as(PARENT);
const stranger = () => as(STRANGER, "anonymous");

before(async () => {
  env = await initializeTestEnvironment({
    // `firebase emulators:exec --project <id>` exports the project as GCLOUD_PROJECT.
    projectId: process.env.GCLOUD_PROJECT || "demo-watchdog",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") },
  });
});
after(() => env.cleanup());

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `children/${CHILD}`), {
      profile: { name: "Emma" }, role: "CHILD", linkedParents: [PARENT],
      pairingActive: false, encActive: false, device: { online: true },
    });
    await setDoc(doc(db, `children/${CHILD}/requests/r1`), {
      kind: "MORE_TIME", appPackage: "", appLabel: "", minutes: 15,
      status: "PENDING", createdAtMillis: 1, respondedAtMillis: 0,
    });
    await setDoc(doc(db, `children/${CHILD}/appRules/a1`), { e: "x", enc: true, updatedAtMillis: 1 });
    await setDoc(doc(db, `children/${CHILD}/live/ring`), { active: true, message: "", nonce: "n", requestedAtMillis: 1 });
    await setDoc(doc(db, `publicKeys/${PARENT}`), { e2ePublicKey: "pk" });
    await setDoc(doc(db, `publicKeys/${PARENT}/devices/dev1`), { e2ePublicKey: "pk", model: "Pixel" });
  });
});

describe("attacks are refused", () => {
  it("nobody but the server can group phones (the kid field)", async () => {
    const kid = { id: "k1", name: "Emma", phones: [CHILD, "child2"] };
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { kid }));
    await assertFails(updateDoc(doc(parent(), `children/${CHILD}`), { kid }));
    await assertFails(setDoc(doc(as("child3", "anonymous"), "children/child3"), { role: "CHILD", kid }));
  });
  it("child cannot change its own linkedParents", async () => {
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { linkedParents: [] }));
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { linkedParents: [PARENT, STRANGER] }));
  });
  it("child cannot reopen pairing or set a pairing code", async () => {
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { pairingActive: true }));
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { pairingCode: "ABCDEFGH" }));
  });
  it("child cannot delete its own doc", async () => {
    await assertFails(deleteDoc(doc(child(), `children/${CHILD}`)));
  });
  it("anyone creating a fake child cannot list parents on it", async () => {
    await assertFails(setDoc(doc(stranger(), `children/${STRANGER}`), {
      profile: { name: "Fake" }, linkedParents: [PARENT],
    }));
  });
  it("publicKeys cannot be listed", async () => {
    await assertFails(getDocs(collection(stranger(), "publicKeys")));
  });
  it("a parent's phones are visible only to them and their children", async () => {
    await assertFails(getDocs(collection(stranger(), `publicKeys/${PARENT}/devices`)));
    await assertFails(getDoc(doc(stranger(), `publicKeys/${PARENT}/devices/dev1`)));
    await assertFails(getDocs(collection(as("otherParent"), `publicKeys/${PARENT}/devices`)));
    await assertSucceeds(getDocs(collection(parent(), `publicKeys/${PARENT}/devices`)));
    await assertSucceeds(getDocs(collection(child(), `publicKeys/${PARENT}/devices`)));
  });
  it("a child asked to link can read the asking parent's phones", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), "children/child2"), { role: "CHILD", linkedParents: [] });
      await setDoc(doc(ctx.firestore(), `children/child2/parentRequests/${PARENT}`), { email: "p@example.test" });
    });
    await assertSucceeds(getDocs(collection(as("child2", "anonymous"), `publicKeys/${PARENT}/devices`)));
    await assertFails(getDocs(collection(as("child3", "anonymous"), `publicKeys/${PARENT}/devices`)));
  });
  it("child cannot approve its own request", async () => {
    await assertFails(updateDoc(doc(child(), `children/${CHILD}/requests/r1`), {
      status: "APPROVED", grantUntilMillis: 4102444800000, respondedAtMillis: 1,
    }));
  });
  it("child cannot create a pre-approved request", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/requests/r2`), {
      kind: "EXTEND_BEDTIME", appPackage: "", appLabel: "", minutes: 0,
      status: "APPROVED", createdAtMillis: 1, respondedAtMillis: 0,
    }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/requests/r3`), {
      kind: "EXTEND_BEDTIME", appPackage: "", appLabel: "", minutes: 0,
      status: "PENDING", createdAtMillis: 1, respondedAtMillis: 0, grantUntilMillis: 4102444800000,
    }));
  });
  it("child cannot write or delete app rules, geofences or settings", async () => {
    await assertFails(deleteDoc(doc(child(), `children/${CHILD}/appRules/a1`)));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/appRules/a2`), { e: "x", enc: true }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/geofences/g1`), { e: "x", enc: true }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/settings/protection`), { uninstallBlocked: false }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/settings/focus`), { e: "x", enc: true }));
  });
  it("child cannot clear the pending-app review list or delete history", async () => {
    await env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), `children/${CHILD}/pendingApps/com.x`), { packageName: "com.x" }));
    await assertFails(deleteDoc(doc(child(), `children/${CHILD}/pendingApps/com.x`)));
  });
  it("child cannot switch off its parents' alerts or the settings lock", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/settings/alerts`), { protectionOff: false, fakeGps: false }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/settings/protection`), { lockSettings: false }, { merge: true }));
  });
  it("nobody can read or write PIN hashes from an app", async () => {
    await assertFails(getDoc(doc(child(), `pinSecrets/${CHILD}`)));
    await assertFails(getDoc(doc(parent(), `pinSecrets/${CHILD}`)));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/settings/protection`), { pinHash: "h", pinSalt: "s" }, { merge: true }));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/settings/protection`), { hasPin: false }, { merge: true }));
  });
  it("child cannot put long text into new-app notifications", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/pendingApps/com.spam`), {
      packageName: "com.spam", label: "x".repeat(101), installedAtMillis: 1,
    }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/pendingApps/com.extra`), {
      packageName: "com.extra", label: "ok", installedAtMillis: 1, body: "phishing text",
    }));
  });
  it("child-written collections only take the expected ids and recipients", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/usage/junk-1`), { e: "x", enc: true }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/trail/anything`), { points: [] }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/inventory/other`), { e: "x" }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/e2eeKeys/${STRANGER}`), { wrapped: "w" }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/e2eeKeys/${STRANGER}/devices/d1`), { wrapped: "w" }));
    await assertSucceeds(deleteDoc(doc(child(), `children/${CHILD}/e2eeKeys/${STRANGER}`)));
  });
  it("user profile is a small fixed shape", async () => {
    await assertSucceeds(setDoc(doc(parent(), `users/${PARENT}`), { name: "Dad", photoUrl: null, dateOfBirthMillis: null, role: "PARENT" }));
    await assertFails(setDoc(doc(parent(), `users/${PARENT}`), { name: "Dad", blob: "x".repeat(1000) }));
    await assertFails(setDoc(doc(parent(), `users/${PARENT}`), { name: "x".repeat(101) }));
  });
  it("a co-parent can't read another parent's link request or resync; removals are visible to the family", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, `children/${CHILD}/parentRequests/${STRANGER}`), { email: "x@y" });
      await setDoc(doc(db, `children/${CHILD}/keyResync/${STRANGER}`), { at: 1 });
      await setDoc(doc(db, `children/${CHILD}/parentRemovals/${STRANGER}`), { email: "x@y" });
    });
    await assertFails(getDoc(doc(parent(), `children/${CHILD}/parentRequests/${STRANGER}`)));
    await assertFails(getDoc(doc(parent(), `children/${CHILD}/keyResync/${STRANGER}`)));
    await assertSucceeds(getDoc(doc(parent(), `children/${CHILD}/parentRemovals/${STRANGER}`)));
    await assertSucceeds(getDoc(doc(child(), `children/${CHILD}/parentRemovals/${STRANGER}`)));
    await assertFails(getDoc(doc(stranger(), `children/${CHILD}/parentRemovals/${STRANGER}`)));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/parentRemovals/${STRANGER}`), { email: "x" }));
  });
  it("restore: only the install reads its token; ring handoff is parent-to-own-doc, child reads", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `restoreTokens/${STRANGER}`), { token: "t", oldChildId: CHILD });
    });
    await assertSucceeds(getDoc(doc(stranger(), `restoreTokens/${STRANGER}`)));
    await assertFails(getDoc(doc(parent(), `restoreTokens/${STRANGER}`)));
    await assertFails(getDoc(doc(child(), `restoreTokens/${STRANGER}`)));
    await assertFails(setDoc(doc(stranger(), `restoreTokens/${STRANGER}`), { token: "forged" }));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/ringImport/${PARENT}`), { wrapped: "w", senderPub: "p", at: 1 }));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/ringImport/${STRANGER}`), { wrapped: "w", senderPub: "p", at: 1 }));
    await assertFails(setDoc(doc(stranger(), `children/${CHILD}/ringImport/${STRANGER}`), { wrapped: "w", senderPub: "p", at: 1 }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/ringImport/${PARENT}`), { wrapped: "w", senderPub: "p", at: 1 }));
    await assertSucceeds(getDoc(doc(child(), `children/${CHILD}/ringImport/${PARENT}`)));
    await assertSucceeds(deleteDoc(doc(child(), `children/${CHILD}/ringImport/${PARENT}`)));
  });
  it("diagnostics: apps add their own bounded events and can't read any", async () => {
    const ev = (uid) => ({ at: 1, atMillis: 1, expireAt: Timestamp.fromMillis(Date.now() + 30 * 86400000), level: "WARN", tag: "e2ee", message: "m", exception: "",
      uid, install: "i", app: "com.shahaabapps.watchdog", version: "0.1.0", model: "Pixel", sdk: 35 });
    await assertSucceeds(setDoc(doc(parent(), "diagEvents/e1"), ev(PARENT)));
    await assertFails(setDoc(doc(parent(), "diagEvents/e2"), ev(CHILD)));
    await assertFails(setDoc(doc(parent(), "diagEvents/e3"), { ...ev(PARENT), message: "x".repeat(501) }));
    await assertFails(setDoc(doc(parent(), "diagEvents/e4"), { ...ev(PARENT), extra: 1 }));
    // Kept 30 days: an expiry years ahead would keep the row forever.
    await assertFails(setDoc(doc(parent(), "diagEvents/e5"), { ...ev(PARENT), expireAt: Timestamp.fromMillis(4102444800000) }));
    await assertFails(setDoc(doc(parent(), "diagEvents/e6"), { ...ev(PARENT), expireAt: 1 }));
    await assertFails(getDoc(doc(parent(), "diagEvents/e1")));
    await assertFails(getDocs(collection(child(), "diagEvents")));
  });
  it("a waiting restore is visible to the child's parents only, and only the server writes it", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `pendingRestores/${CHILD}`), { newChildId: "n", parentId: PARENT });
    });
    await assertSucceeds(getDoc(doc(parent(), `pendingRestores/${CHILD}`)));
    await assertFails(getDoc(doc(stranger(), `pendingRestores/${CHILD}`)));
    await assertFails(setDoc(doc(parent(), `pendingRestores/${CHILD}`), { newChildId: "x" }));
    await assertFails(deleteDoc(doc(parent(), `pendingRestores/${CHILD}`)));
  });
  it("only the owner can delete their shared key", async () => {
    await assertSucceeds(setDoc(doc(parent(), `publicKeys/${PARENT}`), { e2ePublicKey: "pk", aad2: true }));
    await assertFails(deleteDoc(doc(stranger(), `publicKeys/${PARENT}`)));
    await assertFails(deleteDoc(doc(child(), `publicKeys/${PARENT}`)));
    await assertSucceeds(deleteDoc(doc(parent(), `publicKeys/${PARENT}`)));
  });
  it("nobody can publish a device key for someone else, or wrap keys as a parent", async () => {
    await assertFails(setDoc(doc(stranger(), `publicKeys/${PARENT}/devices/evil`), { e2ePublicKey: "attacker", aad2: true }));
    await assertFails(setDoc(doc(child(), `publicKeys/${PARENT}/devices/evil`), { e2ePublicKey: "attacker" }));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/e2eeKeys/${PARENT}/devices/dev1`), { wrapped: "w" }));
    await assertFails(getDoc(doc(stranger(), `children/${CHILD}/e2eeKeys/${PARENT}/devices/dev1`)));
  });
  it("child cannot change its home time zone (schedules follow it)", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/settings/timezone`), { zoneId: "Pacific/Kiritimati" }));
  });
  it("catch-all no longer lets the child write anywhere", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/anything/x`), { a: 1 }));
  });
  it("child cannot issue parent commands", async () => {
    await assertFails(setDoc(doc(child(), `children/${CHILD}/commands/screenshot`), { nonce: 1 }));
  });
  it("parent cannot rewrite linkedParents directly (unlink goes through a function)", async () => {
    await assertFails(updateDoc(doc(parent(), `children/${CHILD}`), { linkedParents: [], pairingActive: true }));
  });
  it("parent cannot forge the child's location", async () => {
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/live/location`), { latitude: 1, longitude: 1 }));
  });
  it("stranger cannot read the child or its requests", async () => {
    await assertFails(getDoc(doc(stranger(), `children/${CHILD}`)));
    await assertFails(getDoc(doc(stranger(), `children/${CHILD}/requests/r1`)));
  });
  it("server-only collections are closed", async () => {
    for (const c of ["pairingInvites", "rateLimits", "childMonitor", "mfaBackupCodes", "pinSecrets"]) {
      await assertFails(getDoc(doc(parent(), `${c}/x`)));
      await assertFails(setDoc(doc(parent(), `${c}/x`), { a: 1 }));
    }
  });
  it("child cannot set a long profile name (push-text abuse) or another role", async () => {
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { "profile.name": "x".repeat(61) }));
    await assertFails(updateDoc(doc(child(), `children/${CHILD}`), { role: "PARENT" }));
  });
  it("a parent can change only the picture and the date of birth on a child's doc", async () => {
    const ref = doc(parent(), `children/${CHILD}`);
    // Nothing but the three profile keys, alone or beside an allowed one.
    await assertFails(updateDoc(ref, { "profile.name": "Em" }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", "profile.name": "Em" }));
    await assertFails(updateDoc(ref, { "profile.photoUrl": "https://example.com/a.png" }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", "profile.note": "x" }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", role: "PARENT" }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", encActive: true }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", "device.online": false }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", linkedParents: [PARENT, STRANGER] }));
    await assertFails(updateDoc(ref, { "profile.character": "LEO", pairingActive: true }));
    await assertFails(updateDoc(ref, { profile: { character: "LEO" } })); // drops the name
    await assertFails(setDoc(ref, { profile: { character: "LEO" }, role: "CHILD", linkedParents: [PARENT] }));
    await assertFails(deleteDoc(ref));
    // Only a character's name, one of the six colours, and a real day.
    await assertFails(updateDoc(ref, { "profile.character": "x".repeat(33) }));
    await assertFails(updateDoc(ref, { "profile.character": "Hello there" }));
    await assertFails(updateDoc(ref, { "profile.character": 3 }));
    await assertFails(updateDoc(ref, { "profile.colour": "BLACK" }));
    await assertFails(updateDoc(ref, { "profile.colour": 2 }));
    await assertFails(updateDoc(ref, { "profile.dateOfBirthMillis": "2014-03-09" }));
    await assertFails(updateDoc(ref, { "profile.dateOfBirthMillis": Date.now() + 3 * 86400000 }));
    await assertFails(updateDoc(ref, { "profile.dateOfBirthMillis": Date.now() - 130 * 366 * 86400000 }));
    // Someone who is not this child's parent, signed in or not.
    await assertFails(updateDoc(doc(stranger(), `children/${CHILD}`), { "profile.character": "LEO" }));
    await assertFails(updateDoc(doc(as("parent2"), `children/${CHILD}`), { "profile.dateOfBirthMillis": 1 }));
    await assertFails(updateDoc(doc(env.unauthenticatedContext().firestore(), `children/${CHILD}`), { "profile.colour": "PINK" }));
  });
  it("child cannot store anything but a character's name and one of the six colours as its picture", async () => {
    const ref = doc(child(), `children/${CHILD}`);
    await assertFails(updateDoc(ref, { "profile.character": "x".repeat(33) }));
    await assertFails(updateDoc(ref, { "profile.character": "free text for a parent to read" }));
    await assertFails(updateDoc(ref, { "profile.colour": "BLACK" }));
    await assertFails(updateDoc(ref, { "profile.colour": ["BLUE"] }));
    // And not on another child's document.
    await assertFails(updateDoc(doc(as("child2", "anonymous"), `children/${CHILD}`), { "profile.character": "LEO" }));
  });
  it("blockAttempts stay sealed, unedited and private to the family", async () => {
    const path = `children/${CHILD}/blockAttempts/b1`;
    // Which app was blocked must never reach the server in plaintext.
    await assertFails(setDoc(doc(child(), path), { enc: true, e: "sealed", atMillis: 1, label: "TikTok" }));
    await assertFails(setDoc(doc(child(), path), { packageName: "com.zhiliaoapp.musically", atMillis: 1 }));
    await assertFails(setDoc(doc(child(), path), { enc: false, e: "sealed", atMillis: 1 }));
    await assertFails(setDoc(doc(child(), path), { enc: true, e: "x".repeat(4096), atMillis: 1 }));
    await assertFails(setDoc(doc(parent(), path), { enc: true, e: "sealed", atMillis: 1 }));
    await assertFails(setDoc(doc(stranger(), path), { enc: true, e: "sealed", atMillis: 1 }));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), path), { enc: true, e: "sealed", atMillis: 1 });
    });
    await assertFails(getDoc(doc(stranger(), path)));
    await assertFails(getDocs(collection(stranger(), `children/${CHILD}/blockAttempts`)));
    await assertFails(updateDoc(doc(child(), path), { e: "other" }));
    await assertFails(deleteDoc(doc(child(), path)));
    await assertFails(deleteDoc(doc(stranger(), path)));
  });
  it("childLocks: the phone can only add, never change or remove", async () => {
    const path = `children/${CHILD}/childLocks/l1`;
    const ok = () => ({ kind: "APP_BLOCK", enc: true, e: "sealed", createdAtMillis: 1 });
    // Sealed only, known kinds only.
    await assertFails(setDoc(doc(child(), path), { ...ok(), enc: false }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), kind: "UNBLOCK" }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/childLocks/nf`), { ...ok(), kind: "APP_NO_FLOATING" }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/childLocks/cp`), { ...ok(), kind: "APP_CHECK_PICTURES" }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/childLocks/nh`), { ...ok(), kind: "APP_NO_HIDDEN" }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), packageName: "com.zhiliaoapp.musically" }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), e: "x".repeat(4096) }));
    // Parents remove them; they don't add them here, nor do strangers.
    await assertFails(setDoc(doc(parent(), path), ok()));
    await assertFails(setDoc(doc(stranger(), path), ok()));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), path), ok());
    });
    // The phone can't loosen or drop one it added.
    await assertFails(updateDoc(doc(child(), path), { kind: "PROTECTION" }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), e: "other" }));
    await assertFails(deleteDoc(doc(child(), path)));
    await assertFails(deleteDoc(doc(stranger(), path)));
    await assertFails(getDoc(doc(stranger(), path)));
  });
  it("childLocks: an unsupervised phone can't add one nobody could remove", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), `children/${CHILD}`), { linkedParents: [] });
    });
    await assertFails(setDoc(doc(child(), `children/${CHILD}/childLocks/l2`),
      { kind: "APP_BLOCK", enc: true, e: "sealed", createdAtMillis: 1 }));
  });
  it("watchShots stay sealed, short-lived, unedited and private to the family", async () => {
    const path = `children/${CHILD}/watchShots/w1`;
    const soon = () => Timestamp.fromMillis(Date.now() + 3 * 86400000);
    const ok = () => ({ enc: true, e: "sealed", data: "img", capturedAtMillis: 1, expireAt: soon() });
    // Which app was watched must never reach the server in plaintext.
    await assertFails(setDoc(doc(child(), path), { ...ok(), label: "TikTok" }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), enc: false }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), e: "x".repeat(4096) }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), data: "x".repeat(900000) }));
    // Kept for days, not forever.
    await assertFails(setDoc(doc(child(), path), { ...ok(), expireAt: Timestamp.fromMillis(Date.now() + 30 * 86400000) }));
    await assertFails(setDoc(doc(parent(), path), ok()));
    await assertFails(setDoc(doc(stranger(), path), ok()));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), path), ok());
    });
    await assertFails(getDoc(doc(stranger(), path)));
    await assertFails(getDocs(collection(stranger(), `children/${CHILD}/watchShots`)));
    await assertFails(updateDoc(doc(child(), path), { data: "other" }));
    await assertFails(deleteDoc(doc(child(), path)));
    await assertFails(deleteDoc(doc(stranger(), path)));
  });
  it("deskShots stay sealed, short-lived, unedited and private to the family", async () => {
    const path = `children/${CHILD}/deskShots/d1`;
    const soon = () => Timestamp.fromMillis(Date.now() + 3 * 86400000);
    const ok = () => ({ enc: true, data: "img", h: false, capturedAtMillis: 1, expireAt: soon() });
    await assertSucceeds(setDoc(doc(child(), path), ok()));
    // A shot the screen hid carries no image but still says so.
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/deskShots/d2`), { ...ok(), data: "", h: true }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), enc: false }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), label: "TikTok" }));
    await assertFails(setDoc(doc(child(), path), { ...ok(), data: "x".repeat(900000) }));
    // Kept for days, not forever.
    await assertFails(setDoc(doc(child(), path), { ...ok(), expireAt: Timestamp.fromMillis(Date.now() + 30 * 86400000) }));
    await assertFails(setDoc(doc(parent(), path), ok()));
    await assertFails(setDoc(doc(stranger(), path), ok()));
    await assertFails(getDoc(doc(stranger(), path)));
    await assertFails(getDocs(collection(stranger(), `children/${CHILD}/deskShots`)));
    await assertFails(updateDoc(doc(child(), path), { data: "other" }));
    await assertFails(deleteDoc(doc(child(), path)));
    await assertFails(deleteDoc(doc(stranger(), path)));
    await assertSucceeds(deleteDoc(doc(parent(), path)));
  });
  it("site reports and alerts stay sealed, bounded and private to the family", async () => {
    // The sites report: sealed only, child-written, bounded, under the one id 'recent'.
    const recent = `children/${CHILD}/sites/recent`;
    await assertFails(setDoc(doc(child(), recent), { enc: false, e: "sealed", updatedAtMillis: 1 }));
    await assertFails(setDoc(doc(child(), recent), { enc: true, e: "sealed", updatedAtMillis: 1, host: "proxy.orb" }));
    await assertFails(setDoc(doc(child(), recent), { enc: true, e: "x".repeat(200001), updatedAtMillis: 1 }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/sites/other`), { enc: true, e: "sealed", updatedAtMillis: 1 }));
    await assertFails(setDoc(doc(parent(), recent), { enc: true, e: "sealed", updatedAtMillis: 1 }));
    await assertFails(getDoc(doc(stranger(), recent)));
    // A flagged-site alert: which site it was must never reach the server in plaintext;
    // only the kind word (proxy/anonymizer) is allowed alongside the sealed detail.
    const alert = `children/${CHILD}/siteAlerts/x1`;
    await assertFails(setDoc(doc(child(), alert), { enc: true, e: "sealed", kind: "proxy", atMillis: 1, host: "proxy.orb" }));
    await assertFails(setDoc(doc(child(), alert), { enc: false, e: "sealed", kind: "proxy", atMillis: 1 }));
    await assertFails(setDoc(doc(child(), alert), { enc: true, e: "sealed", kind: "malware", atMillis: 1 }));
    await assertFails(setDoc(doc(child(), alert), { enc: true, e: "x".repeat(4001), kind: "proxy", atMillis: 1 }));
    await assertFails(setDoc(doc(parent(), alert), { enc: true, e: "sealed", kind: "proxy", atMillis: 1 }));
    await assertFails(setDoc(doc(stranger(), alert), { enc: true, e: "sealed", kind: "proxy", atMillis: 1 }));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), alert), { enc: true, e: "sealed", kind: "proxy", atMillis: 1 });
    });
    await assertFails(getDoc(doc(stranger(), alert)));
    await assertFails(getDocs(collection(stranger(), `children/${CHILD}/siteAlerts`)));
    await assertFails(updateDoc(doc(child(), alert), { e: "other" }));
    await assertFails(deleteDoc(doc(child(), alert))); // only a parent clears it
    await assertFails(deleteDoc(doc(stranger(), alert)));
  });
});

describe("legitimate app writes still work", () => {
  it("child creates its doc unsupervised and saves its profile", async () => {
    const db = as("child2", "anonymous");
    await assertSucceeds(setDoc(doc(db, "children/child2"), { profile: { name: "Sam" }, role: "CHILD" }, { merge: true }));
    await assertSucceeds(setDoc(doc(db, "children/child2"), { profile: { name: "Sammy" }, role: "CHILD" }, { merge: true }));
  });
  it("the child's picture and date of birth: a parent sets them, the child sets its own, old docs keep working", async () => {
    const ref = doc(parent(), `children/${CHILD}`);
    const born = Date.UTC(2014, 2, 9);
    // The seeded doc has neither field, as every doc written before this had.
    await assertSucceeds(updateDoc(ref, { "profile.character": "OMAR_SWEEP" }));
    await assertSucceeds(updateDoc(ref, { "profile.colour": "VIOLET" }));
    await assertSucceeds(updateDoc(ref, { "profile.character": "MIA", "profile.colour": "PINK" }));
    await assertSucceeds(updateDoc(ref, { "profile.dateOfBirthMillis": born }));
    await assertSucceeds(updateDoc(ref, { "profile.dateOfBirthMillis": Date.UTC(1960, 0, 1) })); // before 1970
    await assertSucceeds(updateDoc(ref, { "profile.dateOfBirthMillis": null }));
    // The child chooses its own, and everything it wrote before still goes through.
    const own = doc(child(), `children/${CHILD}`);
    await assertSucceeds(updateDoc(own, { "profile.character": "LEO" }));
    await assertSucceeds(updateDoc(own, { "profile.colour": "GREEN" }));
    await assertSucceeds(setDoc(own, { profile: { name: "Emma", photoUrl: null, dateOfBirthMillis: born }, role: "CHILD" }, { merge: true }));
    await assertSucceeds(setDoc(own, { device: { online: true, lastSeenMillis: 3 } }, { merge: true }));
    const after = (await getDoc(own)).data().profile;
    if (after.name !== "Emma" || after.character !== "LEO" || after.colour !== "GREEN") throw new Error("profile changed");
    // A date the child's phone typed long ago, outside what a parent may type, does not stop the parent's picture.
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), `children/${CHILD}`), { "profile.dateOfBirthMillis": Date.now() + 30 * 86400000 });
    });
    await assertSucceeds(updateDoc(ref, { "profile.character": "NOAH" }));
    await assertSucceeds(updateDoc(ref, { "profile.dateOfBirthMillis": born }));
  });
  it("child heartbeat, permissions and guard flags", async () => {
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}`), {
      device: { online: true, lastSeenMillis: 2, hb: "x", hbEnc: true, guard: {
        accessibility: true, usageAccess: true, admin: true, clockOk: true, gpsGenuine: true, tz: "Asia/Dubai", homeTz: "Asia/Dubai",
      } },
      encActive: true,
    }, { merge: true }));
  });
  it("child creates and withdraws a pending request", async () => {
    const ref = doc(child(), `children/${CHILD}/requests/r9`);
    await assertSucceeds(setDoc(ref, {
      kind: "UNLOCK_APP", appPackage: "com.game", appLabel: "Game", minutes: 30,
      status: "PENDING", createdAtMillis: 5, respondedAtMillis: 0,
    }));
    await assertSucceeds(deleteDoc(ref));
  });
  it("parent gives time for one app without being asked, and nothing else that way", async () => {
    const give = (id, over = {}) => setDoc(doc(parent(), `children/${CHILD}/requests/${id}`), {
      kind: "MORE_TIME", appPackage: "com.game", appLabel: "Game", minutes: 15,
      status: "APPROVED", createdAtMillis: 7, respondedAtMillis: 7, grantUntilMillis: 0, ...over,
    });
    await assertSucceeds(give("g1"));
    // Only a short, plain grant of time for a named app.
    await assertFails(give("g2", { minutes: 600 }));
    await assertFails(give("g3", { minutes: 0 }));
    await assertFails(give("g4", { appPackage: "" }));
    await assertFails(give("g5", { kind: "EXTEND_BEDTIME" }));
    await assertFails(give("g6", { kind: "UNLOCK_APP" }));
    await assertFails(give("g7", { status: "PENDING" }));
    await assertFails(give("g8", { grantUntilMillis: 4102444800000 }));
    await assertFails(give("g9", { respondedAtMillis: 1 }));
    await assertFails(give("g10", { extra: true }));
    // Not the child, and not someone outside the family.
    await assertFails(setDoc(doc(child(), `children/${CHILD}/requests/g11`), {
      kind: "MORE_TIME", appPackage: "com.game", appLabel: "Game", minutes: 15,
      status: "APPROVED", createdAtMillis: 7, respondedAtMillis: 7, grantUntilMillis: 0,
    }));
    await assertFails(setDoc(doc(stranger(), `children/${CHILD}/requests/g12`), {
      kind: "MORE_TIME", appPackage: "com.game", appLabel: "Game", minutes: 15,
      status: "APPROVED", createdAtMillis: 7, respondedAtMillis: 7, grantUntilMillis: 0,
    }));
  });
  it("parent opens the apps at bedtime for up to an hour without being asked; nobody else can", async () => {
    const stayUp = { kind: "EXTEND_BEDTIME", appPackage: "", appLabel: "", minutes: 60,
      status: "APPROVED", createdAtMillis: 7, respondedAtMillis: 7, grantUntilMillis: 0 };
    const open = (id, over = {}) => setDoc(doc(parent(), `children/${CHILD}/requests/${id}`), { ...stayUp, ...over });
    await assertSucceeds(open("b1"));
    await assertSucceeds(open("b2", { minutes: 1 }));
    // At most an hour, for no app, already approved, counted from now, and nothing more.
    await assertFails(open("b3", { minutes: 61 }));
    await assertFails(open("b4", { minutes: 120 }));
    await assertFails(open("b5", { minutes: 0 }));
    await assertFails(open("b6", { minutes: "60" }));
    await assertFails(open("b7", { appPackage: "com.game" }));
    await assertFails(open("b8", { status: "PENDING" }));
    await assertFails(open("b9", { grantUntilMillis: 4102444800000 }));
    await assertFails(open("b10", { respondedAtMillis: 1 }));
    await assertFails(open("b11", { extra: true }));
    await assertFails(open("b12", { kind: "UNLOCK_APP" }));
    await assertFails(open("b13", { kind: "LIFT_HOURS" }));
    // Not the child's own phone, and not someone outside the family.
    await assertFails(setDoc(doc(child(), `children/${CHILD}/requests/b14`), stayUp));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/requests/b15`), { ...stayUp, minutes: 15 }));
    await assertFails(setDoc(doc(stranger(), `children/${CHILD}/requests/b16`), stayUp));
    // The child still asks to stay up the usual way: waiting for an answer.
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/requests/b17`), {
      kind: "EXTEND_BEDTIME", appPackage: "", appLabel: "", minutes: 15,
      status: "PENDING", createdAtMillis: 8, respondedAtMillis: 0,
    }));
  });
  it("parent shortens a running grant; the child cannot touch it", async () => {
    const path = `children/${CHILD}/requests/s1`;
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), path), {
        kind: "MORE_TIME", appPackage: "com.game", appLabel: "Game", minutes: 30,
        status: "APPROVED", createdAtMillis: 7, respondedAtMillis: 7, grantUntilMillis: 5000,
      });
    });
    // Only the end is written; when it was approved stays.
    await assertSucceeds(updateDoc(doc(parent(), path), { grantUntilMillis: 4000 }));
    // Nothing else about the grant can be changed along with it.
    await assertFails(updateDoc(doc(parent(), path), { grantUntilMillis: 3000, minutes: 600 }));
    await assertFails(updateDoc(doc(parent(), path), { grantUntilMillis: 3000, appPackage: "com.other" }));
    await assertFails(updateDoc(doc(parent(), path), { grantUntilMillis: 3000, kind: "UNLOCK_APP" }));
    await assertFails(updateDoc(doc(parent(), path), { grantUntilMillis: 3000, createdAtMillis: 9 }));
    // Neither the child's own phone nor a stranger can move the end, in either direction.
    await assertFails(updateDoc(doc(child(), path), { grantUntilMillis: 3000 }));
    await assertFails(updateDoc(doc(child(), path), { grantUntilMillis: 9000 }));
    await assertFails(updateDoc(doc(stranger(), path), { grantUntilMillis: 3000 }));
  });
  it("parent approves and denies requests", async () => {
    await assertSucceeds(updateDoc(doc(parent(), `children/${CHILD}/requests/r1`), {
      status: "APPROVED", respondedAtMillis: 9, grantUntilMillis: 0,
    }));
  });
  it("parent manages rules, geofences, settings", async () => {
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/appRules/a2`), { e: "x", enc: true, updatedAtMillis: 1 }));
    await assertSucceeds(deleteDoc(doc(parent(), `children/${CHILD}/appRules/a1`)));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/geofences/g1`), { e: "x", enc: true, radiusMeters: 100 }));
    // A child's profile picture is stored sealed only.
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/settings/photo`), { e: "sealed", enc: true, updatedAtMillis: 1 }));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/settings/photo`), { jpeg: "plain", updatedAtMillis: 1 }));
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/settings/photo`), { e: "x", enc: false }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/settings/photo`), { e: "sealed", enc: true }));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/settings/tracking`), { mode: "x", updatedAtMillis: 1 }));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/settings/timezone`), { zoneId: "Asia/Dubai", updatedAtMillis: 1 }));
    await assertSucceeds(getDoc(doc(child(), `children/${CHILD}/settings/timezone`)));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/settings/alerts`), { protectionOff: true, clockChanged: false, fakeGps: true, travel: true, noCheckIn: false }));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/settings/protection`), { uninstallBlocked: false, lockSettings: true }, { merge: true }));
  });
  it("live: child location, parent ring, child stops ring", async () => {
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/live/location`), { e: "x", enc: true, accuracyMeters: 5, timestampMillis: 1 }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/live/locationStatus`), { state: "tracking" }));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/live/ring`), { active: true, message: "hi", nonce: "n2", requestedAtMillis: 2 }));
    await assertSucceeds(updateDoc(doc(child(), `children/${CHILD}/live/ring`), { active: false }));
  });
  it("commands: parent issues, child reports screenshot status", async () => {
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/commands/screenshot`), { nonce: 1 }));
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/commands/location`), { nonce: 1 }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/commands/screenshotStatus`), { status: "ok", atMillis: 1 }));
  });
  it("child-written telemetry collections", async () => {
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/trail/2026-10-19`), { points: [] }, { merge: true }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/usage/2026-10-19`), { e: "x", enc: true }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/inventory/installed`), { e: "x", enc: true }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/travelHistory/t1`), { e: "x", enc: true }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/geofenceEvents/e1`), { geofenceId: "g", transition: "EXIT", timestampMillis: 1 }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/screenshots/s1`), { data: "x", capturedAtMillis: 1, enc: true }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/pendingApps/com.new`), { packageName: "com.new", label: "New", installedAtMillis: 1 }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/e2eeKeys/${PARENT}`), { wrapped: "w" }));
  });
  it("blockAttempts: child records a sealed attempt, parent reads and clears it", async () => {
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/blockAttempts/b1`), { enc: true, e: "sealed", atMillis: 1 }));
    await assertSucceeds(getDoc(doc(parent(), `children/${CHILD}/blockAttempts/b1`)));
    await assertSucceeds(getDocs(collection(parent(), `children/${CHILD}/blockAttempts`)));
    await assertSucceeds(deleteDoc(doc(parent(), `children/${CHILD}/blockAttempts/b1`)));
  });
  it("sites: child writes the sealed report and flags a proxy, parent reads and clears the alert", async () => {
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/sites/recent`), { enc: true, e: "sealed", updatedAtMillis: 1 }));
    await assertSucceeds(getDoc(doc(parent(), `children/${CHILD}/sites/recent`)));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/siteAlerts/a1`), { enc: true, e: "sealed", kind: "proxy", atMillis: 1 }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/siteAlerts/a2`), { enc: true, e: "sealed", kind: "anonymizer", atMillis: 2 }));
    await assertSucceeds(getDocs(collection(parent(), `children/${CHILD}/siteAlerts`)));
    await assertSucceeds(deleteDoc(doc(parent(), `children/${CHILD}/siteAlerts/a1`)));
  });
  it("messages home: the child sends a fixed kind, a parent reads and clears it, nobody edits it", async () => {
    const path = `children/${CHILD}/messages/m1`;
    await assertSucceeds(setDoc(doc(child(), path), { kind: "ON_MY_WAY", createdAtMillis: 1 }));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/messages/m2`), { kind: "HELP", createdAtMillis: 2 }));
    // No free text, no other kind, no extra field.
    await assertFails(setDoc(doc(child(), `children/${CHILD}/messages/m3`), { kind: "ANYTHING", createdAtMillis: 3 }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/messages/m4`), { kind: "HERE", createdAtMillis: 4, text: "hi" }));
    await assertFails(setDoc(doc(child(), `children/${CHILD}/messages/m5`), { kind: "HERE", createdAtMillis: "now" }));
    // Only this child sends; a parent or a stranger cannot write one.
    await assertFails(setDoc(doc(parent(), `children/${CHILD}/messages/m6`), { kind: "HERE", createdAtMillis: 6 }));
    await assertFails(setDoc(doc(stranger(), `children/${CHILD}/messages/m7`), { kind: "HERE", createdAtMillis: 7 }));
    await assertFails(getDoc(doc(stranger(), path)));
    await assertFails(updateDoc(doc(child(), path), { kind: "HELP" }));
    await assertFails(updateDoc(doc(parent(), path), { kind: "HELP" }));
    await assertFails(deleteDoc(doc(child(), path)));
    await assertSucceeds(getDocs(collection(parent(), `children/${CHILD}/messages`)));
    await assertSucceeds(deleteDoc(doc(parent(), path)));
  });
  it("childLocks: the phone adds a sealed lock, a parent reads and removes it", async () => {
    const path = `children/${CHILD}/childLocks/l3`;
    await assertSucceeds(setDoc(doc(child(), path), { kind: "QUIET_TIME", enc: true, e: "sealed", createdAtMillis: 1 }));
    for (const kind of ["APP_ALLOWED_HOURS", "APP_SUPERVISE", "INSTALL_ALL"]) {
      await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/childLocks/k_${kind}`), { kind, enc: true, e: "sealed", createdAtMillis: 1 }));
    }
    await assertSucceeds(getDocs(collection(child(), `children/${CHILD}/childLocks`)));
    await assertSucceeds(getDocs(collection(parent(), `children/${CHILD}/childLocks`)));
    await assertSucceeds(deleteDoc(doc(parent(), path)));
  });
  it("watchShots: child adds a sealed shot, parent reads and deletes it", async () => {
    const path = `children/${CHILD}/watchShots/w2`;
    await assertSucceeds(setDoc(doc(child(), path), {
      enc: true, e: "sealed", data: "img", capturedAtMillis: 1, expireAt: Timestamp.fromMillis(Date.now() + 3 * 86400000),
    }));
    // An app that hid its screen: no image.
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/watchShots/w3`), {
      enc: true, e: "sealed", data: "", capturedAtMillis: 2, expireAt: Timestamp.fromMillis(Date.now() + 3 * 86400000),
    }));
    await assertSucceeds(getDocs(query(collection(parent(), `children/${CHILD}/watchShots`), where("capturedAtMillis", ">", 0))));
    await assertSucceeds(deleteDoc(doc(parent(), path)));
  });
  it("parent clears events, screenshots and reviewed apps", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await setDoc(doc(db, `children/${CHILD}/geofenceEvents/e1`), { a: 1 });
      await setDoc(doc(db, `children/${CHILD}/screenshots/s1`), { a: 1 });
      await setDoc(doc(db, `children/${CHILD}/pendingApps/com.x`), { a: 1 });
    });
    await assertSucceeds(deleteDoc(doc(parent(), `children/${CHILD}/geofenceEvents/e1`)));
    await assertSucceeds(deleteDoc(doc(parent(), `children/${CHILD}/screenshots/s1`)));
    await assertSucceeds(deleteDoc(doc(parent(), `children/${CHILD}/pendingApps/com.x`)));
  });
  it("parent lists its children and reads data; child reads its parent requests", async () => {
    await assertSucceeds(getDocs(query(collection(parent(), "children"), where("linkedParents", "array-contains", PARENT))));
    await assertSucceeds(getDocs(collection(parent(), `children/${CHILD}/requests`)));
    await assertSucceeds(getDocs(collection(child(), `children/${CHILD}/parentRequests`)));
  });
  it("public keys: fetch by id, write own", async () => {
    await assertSucceeds(getDoc(doc(child(), `publicKeys/${PARENT}`)));
    await assertSucceeds(setDoc(doc(child(), `publicKeys/${CHILD}`), { e2ePublicKey: "ck" }, { merge: true }));
    await assertSucceeds(setDoc(doc(parent(), `publicKeys/${PARENT}`), { e2ePublicKey: "pk", aad2: true }, { merge: true }));
    await assertFails(setDoc(doc(parent(), `publicKeys/${PARENT}`), { e2ePublicKey: "pk", other: 1 }, { merge: true }));
  });
  it("per-device keys: owner publishes/removes, child wraps per device", async () => {
    await assertSucceeds(setDoc(doc(parent(), `publicKeys/${PARENT}/devices/dev1`), { e2ePublicKey: "pk", aad2: true, model: "Pixel 8", updatedAt: 1 }));
    await assertSucceeds(getDocs(collection(child(), `publicKeys/${PARENT}/devices`)));
    await assertSucceeds(setDoc(doc(child(), `children/${CHILD}/e2eeKeys/${PARENT}/devices/dev1`), { wrapped: "w", ringFp: "r", parentKeyFp: "f", updatedAt: 1 }));
    await assertSucceeds(getDoc(doc(parent(), `children/${CHILD}/e2eeKeys/${PARENT}/devices/dev1`)));
    await assertSucceeds(deleteDoc(doc(parent(), `publicKeys/${PARENT}/devices/dev1`)));
  });
  it("key resync request and clear", async () => {
    await assertSucceeds(setDoc(doc(parent(), `children/${CHILD}/keyResync/${PARENT}`), { at: 1 }));
    await assertSucceeds(deleteDoc(doc(child(), `children/${CHILD}/keyResync/${PARENT}`)));
  });
});
