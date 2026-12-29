/**
 * Deleting an account and everything kept for it.
 *
 *  - A parent (Watch Dog) deletes their own account. A child they alone
 *    supervise is erased with them (its records, pictures and sign-in); where
 *    another parent remains, the caller is only removed from that child.
 *  - A Shield phone may delete its own account only while nobody supervises it.
 *    A supervised phone can't: that would remove its restrictions, which only a
 *    parent may do.
 */
const { HttpsError } = require("firebase-functions/v2/https");
const { onCall } = require("./trace");
const { getFirestore } = require("firebase-admin/firestore");
const { getStorage } = require("firebase-admin/storage");
const { getAuth } = require("firebase-admin/auth");
const pairing = require("./pairing")._internal;

// A parent must have just signed in (or confirmed their password).
const RECENT_SIGN_IN_S = 10 * 60;
const db = () => getFirestore();

/** What to do with each child the caller supervises: erase it, or only leave it. */
function planFor(uid, children) {
  const erase = [];
  const leave = [];
  for (const c of children) {
    const others = (c.linkedParents || []).filter((p) => p !== uid);
    (others.length === 0 ? erase : leave).push(c.id);
  }
  return { erase, leave };
}

function signedInRecently(token, nowMs) {
  const at = Number(token && token.auth_time) || 0;
  return at > 0 && nowMs / 1000 - at <= RECENT_SIGN_IN_S;
}

async function deleteWhere(collection, field, value) {
  for (;;) {
    const snap = await db().collection(collection).where(field, "==", value).limit(300).get();
    if (snap.empty) return;
    const batch = db().batch();
    snap.docs.forEach((d) => batch.delete(d.ref));
    await batch.commit();
  }
}

/** Everything kept under one account id, whichever app it belongs to, and its sign-in. */
async function erasePerson(id, bucket) {
  await db().recursiveDelete(db().doc(`users/${id}`));
  await db().recursiveDelete(db().doc(`publicKeys/${id}`));
  await Promise.all(["mfaBackupCodes", "restoreTokens"].map((c) => db().doc(`${c}/${id}`).delete()));
  await deleteWhere("diagEvents", "uid", id);
  const storage = getStorage().bucket(bucket);
  await storage.file(`avatars/${id}.jpg`).delete({ ignoreNotFound: true }).catch(() => {});
  await getAuth().deleteUser(id).catch((e) => {
    if (!e || e.code !== "auth/user-not-found") throw e;
  });
}

async function eraseChild(childId, bucket) {
  const ref = db().doc(`children/${childId}`);
  const snap = await ref.get();
  if (snap.exists && snap.get("kid")) await require("./kids")._internal.detachFromKid(childId);
  await db().recursiveDelete(ref);
  await Promise.all(["childMonitor", "pinSecrets", "pendingRestores"].map((c) => db().doc(`${c}/${childId}`).delete()));
  await deleteWhere("pairingInvites", "childId", childId);
  await getStorage().bucket(bucket).deleteFiles({ prefix: `screenshots/${childId}/` }).catch(() => {});
  await erasePerson(childId, bucket);
}

async function leaveChild(childId, uid) {
  const ref = db().doc(`children/${childId}`);
  await db().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) return;
    const remaining = (snap.get("linkedParents") || []).filter((p) => p !== uid);
    tx.update(ref, { linkedParents: remaining, pairingActive: remaining.length === 0 });
  });
  await db().recursiveDelete(db().doc(`children/${childId}/e2eeKeys/${uid}`));
  await Promise.all(["parentRequests", "keyResync", "ringImport"]
    .map((c) => db().doc(`children/${childId}/${c}/${uid}`).delete()));
}

function makeDeleteAccount(bucket) {
  return onCall(async (request) => {
    const uid = request.auth && request.auth.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Sign in required.", { reason: "auth.signIn" });
    const own = await db().doc(`children/${uid}`).get();
    if (own.exists && (own.get("linkedParents") || []).length > 0) {
      throw new HttpsError("permission-denied",
        "This phone is supervised. Only a parent can remove it, from Okiddo.", { reason: "account.supervised" });
    }
    if (!pairing.isAnonymous(request.auth) && !signedInRecently(request.auth.token, Date.now())) {
      throw new HttpsError("failed-precondition", "Confirm your password again to delete your account.", { reason: "account.reauth" });
    }
    const snap = await db().collection("children").where("linkedParents", "array-contains", uid).get();
    const plan = planFor(uid, snap.docs.map((d) => ({ id: d.id, linkedParents: d.get("linkedParents") })));
    for (const id of plan.leave) await leaveChild(id, uid);
    for (const id of plan.erase) await eraseChild(id, bucket);
    if (own.exists) await eraseChild(uid, bucket);
    else await erasePerson(uid, bucket);
    return { ok: true, erased: plan.erase.length, left: plan.leave.length };
  });
}

module.exports = { makeDeleteAccount, _test: { planFor, signedInRecently, RECENT_SIGN_IN_S } };
