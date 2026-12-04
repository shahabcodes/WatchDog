// Pure helpers the function modules already expose for tests (_test / _internal).
// Loading the modules needs firebase-functions/firebase-admin installed (npm ci),
// but nothing here talks to Firebase.
const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const { HttpsError } = require("firebase-functions/v2/https");

const pairing = require("../pairing");
const kids = require("../kids");
const mfa = require("../mfaBackupCodes");
const pin = require("../pin");

const CODE_ALPHABET = /^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]+$/;

describe("pairing helpers", () => {
  const { normalizeCode, newCode } = pairing._test;
  const { requireId, isAnonymous, CODE_LENGTH } = pairing._internal;

  it("normalizes typed pairing codes", () => {
    assert.equal(normalizeCode("ab-cd 23 4x"), "ABCD234X");
    assert.equal(normalizeCode(undefined), "");
  });
  it("makes codes of the right length from the unambiguous alphabet", () => {
    for (let i = 0; i < 50; i++) {
      const code = newCode();
      assert.equal(code.length, CODE_LENGTH);
      assert.match(code, CODE_ALPHABET);
    }
  });
  it("accepts only path-safe ids", () => {
    assert.equal(requireId("abc_-XYZ09", "child"), "abc_-XYZ09");
    assert.equal(requireId("a".repeat(128), "child"), "a".repeat(128));
    for (const bad of ["", "a/b", "../x", "a b", "a".repeat(129), 5, null, undefined]) {
      assert.throws(() => requireId(bad, "child"), (e) => e instanceof HttpsError && e.code === "invalid-argument");
    }
  });
  it("treats missing or anonymous auth as anonymous", () => {
    assert.equal(isAnonymous(null), true);
    assert.equal(isAnonymous({}), true);
    assert.equal(isAnonymous({ token: {} }), true);
    assert.equal(isAnonymous({ token: { firebase: { sign_in_provider: "anonymous" } } }), true);
    assert.equal(isAnonymous({ token: { firebase: { sign_in_provider: "password" } } }), false);
    assert.equal(isAnonymous({ token: { firebase: { sign_in_provider: "google.com" } } }), false);
  });
});

describe("kids helpers", () => {
  const { sameParents, displayName } = kids._internal;

  it("compares parent lists ignoring order, without changing them", () => {
    const a = ["p2", "p1"];
    assert.equal(sameParents(a, ["p1", "p2"]), true);
    assert.deepEqual(a, ["p2", "p1"]);
    assert.equal(sameParents(["p1"], ["p1", "p2"]), false);
    assert.equal(sameParents(["p1", "p1"], ["p1", "p2"]), false);
    assert.equal(sameParents(null, []), true);
    assert.equal(sameParents(undefined, ["p1"]), false);
  });
  it("prefers the kid's name, then the phone's profile name, then the fallback", () => {
    assert.equal(displayName({ kid: { name: "  Emma  " }, profile: { name: "Phone" } }, "Your child"), "Emma");
    assert.equal(displayName({ kid: { name: "" }, profile: { name: "Leo   Smith" } }, "Your child"), "Leo Smith");
    assert.equal(displayName({ profile: {} }, "Your child"), "Your child");
    assert.equal(displayName(null, "your child"), "your child");
    assert.equal(displayName({ kid: { name: 7 } }, "Your child"), "Your child");
  });
  it("caps names at 60 characters", () => {
    assert.equal(displayName({ profile: { name: "x".repeat(100) } }, "f").length, 60);
  });
});

describe("MFA backup code helpers", () => {
  const { newCode, normalizeCode, hashCode, findMatch, makeCodeSet, codesValidFor, totpFactor } = mfa._test;

  it("formats codes as XXXXX-XXXXX", () => {
    for (let i = 0; i < 50; i++) {
      const code = newCode();
      assert.match(code, /^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{5}-[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{5}$/);
    }
  });
  it("normalizes typed codes", () => {
    assert.equal(normalizeCode("abcde fghjk"), "ABCDEFGHJK");
    assert.equal(normalizeCode(" abcde-fghjk "), "ABCDEFGHJK");
    assert.equal(normalizeCode(null), "");
  });
  it("hashes with the salt", () => {
    assert.match(hashCode("s", "ABCDEFGHJK"), /^[0-9a-f]{64}$/);
    assert.equal(hashCode("s", "ABCDEFGHJK"), hashCode("s", "ABCDEFGHJK"));
    assert.notEqual(hashCode("s1", "ABCDEFGHJK"), hashCode("s2", "ABCDEFGHJK"));
  });
  it("makes ten distinct codes whose stored entries hold no plain code", () => {
    const { codes, entries } = makeCodeSet();
    assert.equal(codes.length, 10);
    assert.equal(new Set(codes).size, 10);
    assert.equal(entries.length, 10);
    for (const e of entries) {
      assert.equal(e.usedAt, null);
      assert.ok(!codes.some((c) => JSON.stringify(e).includes(normalizeCode(c))));
    }
  });
  it("finds the matching unused code, however it was typed", () => {
    const { codes, entries } = makeCodeSet();
    assert.equal(findMatch(entries, codes[3]), 3);
    assert.equal(findMatch(entries, codes[7].toLowerCase().replace("-", " ")), 7);
  });
  it("refuses used, wrong and malformed codes", () => {
    const { codes, entries } = makeCodeSet();
    entries[2].usedAt = { seconds: 1 };
    assert.equal(findMatch(entries, codes[2]), -1);
    const wrong = codes[0].slice(0, -1) + (codes[0].endsWith("2") ? "3" : "2");
    if (!codes.includes(wrong)) assert.equal(findMatch(entries, wrong), -1);
    assert.equal(findMatch(entries, codes[0].slice(0, 9)), -1);
    assert.equal(findMatch(entries, ""), -1);
    assert.equal(findMatch([], codes[0]), -1);
  });
  it("picks the TOTP factor", () => {
    const totp = { factorId: "totp", uid: "t1" };
    assert.equal(totpFactor({ multiFactor: { enrolledFactors: [{ factorId: "phone" }, totp] } }), totp);
    assert.equal(totpFactor({ multiFactor: { enrolledFactors: [{ factorId: "phone" }] } }), null);
    assert.equal(totpFactor({}), null);
  });
  it("counts codes only if made after the current authenticator was enrolled", () => {
    const at = (ms) => ({ toMillis: () => ms });
    const factor = { enrollmentTime: new Date(1_000_000).toUTCString() };
    assert.equal(codesValidFor({ codes: [], generatedAt: at(2_000_000) }, factor), true);
    assert.equal(codesValidFor({ codes: [], generatedAt: at(1_000_000) }, factor), true);
    assert.equal(codesValidFor({ codes: [], generatedAt: at(999_000) }, factor), false);
    assert.equal(codesValidFor({ codes: [], generatedAt: at(2_000_000) }, { enrollmentTime: "not a date" }), false);
    assert.equal(codesValidFor({ codes: [], generatedAt: at(2_000_000) }, {}), false);
    assert.equal(codesValidFor({ codes: [], generatedAt: at(2_000_000) }, null), false);
    assert.equal(codesValidFor({ generatedAt: at(2_000_000) }, factor), false);
    assert.equal(codesValidFor({ codes: [] }, factor), false);
    assert.equal(codesValidFor(null, factor), false);
  });
});

describe("removal PIN hashing", () => {
  const { hashPin, verifyHash } = pin._test;

  it("verifies the right PIN and refuses others", async () => {
    const { salt, hash } = await hashPin("123456789012345");
    assert.equal(await verifyHash("123456789012345", salt, hash), true);
    assert.equal(await verifyHash("123456789012346", salt, hash), false);
  });
  it("salts every hash", async () => {
    const a = await hashPin("123456789012345");
    const b = await hashPin("123456789012345");
    assert.notEqual(a.salt, b.salt);
    assert.notEqual(a.hash, b.hash);
  });
  it("refuses when nothing is stored", async () => {
    assert.equal(await verifyHash("123456789012345", "", ""), false);
    assert.equal(await verifyHash("123456789012345", null, undefined), false);
  });
});
