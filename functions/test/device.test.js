const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const { STALE_MS, OFF_STALE_MS, wordOf, extraOf, saidOff, isStale } = require("../lib/device");
const { updateAlerts } = require("../lib/update");

describe("a child's device", () => {
  it("is a phone unless it says it is a computer", () => {
    assert.equal(wordOf({ kind: "computer" }), "computer");
    assert.deepEqual(extraOf({ kind: "computer" }), { device: "computer" });
    for (const guard of [undefined, null, {}, { kind: "tablet" }, { kind: 1 }]) {
      assert.equal(wordOf(guard), "phone");
      assert.deepEqual(extraOf(guard), {});
    }
  });
  it("can only say it is being switched off when it is a computer", () => {
    assert.equal(saidOff({ kind: "computer", off: true }), true);
    for (const guard of [undefined, { off: true }, { kind: "phone", off: true }, { kind: "computer" },
      { kind: "computer", off: "true" }]) {
      assert.equal(saidOff(guard), false);
    }
  });
  it("is told about after 3 hours, or 3 days once it said it was going off", () => {
    assert.equal(isStale(STALE_MS, false), true);
    assert.equal(isStale(STALE_MS, undefined), true);
    assert.equal(isStale(STALE_MS - 1, false), false);
    assert.equal(isStale(STALE_MS, true), false);
    assert.equal(isStale(OFF_STALE_MS, true), true);
  });
  it("is called a computer when Okiddo Kids changes on it", () => {
    const [a] = updateAlerts({ ver: 2, kind: "computer" }, { ver: 1, kind: "computer" }, "Leo");
    assert.equal(a.title, "Okiddo Kids on Leo's computer went back to an older version");
    assert.equal(a.extra.device, "computer");
    const [b] = updateAlerts({ ver: 2 }, { ver: 1 }, "Leo");
    assert.equal(b.title, "Okiddo Kids on Leo's phone went back to an older version");
    assert.equal("device" in b.extra, false);
  });
});
