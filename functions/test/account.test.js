const test = require("node:test");
const assert = require("node:assert");
const { planFor, signedInRecently, RECENT_SIGN_IN_S } = require("../account")._test;

test("a child only the caller supervises is erased; one with another parent is only left", () => {
  const plan = planFor("p1", [
    { id: "a", linkedParents: ["p1"] },
    { id: "b", linkedParents: ["p1", "p2"] },
    { id: "c", linkedParents: ["p2", "p1"] },
  ]);
  assert.deepStrictEqual(plan, { erase: ["a"], leave: ["b", "c"] });
});

test("nothing to do without children", () => {
  assert.deepStrictEqual(planFor("p1", []), { erase: [], leave: [] });
});

test("only a recent sign-in may delete", () => {
  const now = 1_000_000_000_000;
  const s = now / 1000;
  assert.ok(signedInRecently({ auth_time: s - 5 }, now));
  assert.ok(signedInRecently({ auth_time: s - RECENT_SIGN_IN_S }, now));
  assert.ok(!signedInRecently({ auth_time: s - RECENT_SIGN_IN_S - 1 }, now));
  assert.ok(!signedInRecently({}, now));
  assert.ok(!signedInRecently(undefined, now));
});
