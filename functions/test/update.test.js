const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const { updateAlerts } = require("../lib/update");

const KEY_A = "e61d077c";
const KEY_B = "0badc0de";

describe("Okiddo Kids update alerts", () => {
  it("says nothing the first time a phone reports its version", () => {
    assert.deepEqual(updateAlerts({}, { ver: 406, vn: "0.1.406", sig: KEY_A, rc: false }, "Leo"), []);
    assert.deepEqual(updateAlerts(undefined, undefined, "Leo"), []);
  });
  it("says nothing when nothing changed", () => {
    const g = { ver: 406, vn: "0.1.406", sig: KEY_A, rc: true };
    assert.deepEqual(updateAlerts(g, { ...g }, "Leo"), []);
  });
  it("reports an ordinary update as safe", () => {
    const [alert, ...rest] = updateAlerts(
      { ver: 406, vn: "0.1.406", sig: KEY_A }, { ver: 407, vn: "0.1.407", sig: KEY_A, rc: false }, "Leo");
    assert.equal(rest.length, 0);
    assert.equal(alert.title, "Okiddo Kids was updated on Leo's phone");
    assert.match(alert.body, /0\.1\.407 \(was 0\.1\.406\)/);
    assert.match(alert.body, /does not change how restrictions work/);
  });
  it("warns when the update changes restriction code, or doesn't say", () => {
    for (const rc of [true, undefined]) {
      const [alert] = updateAlerts({ ver: 406, sig: KEY_A }, { ver: 407, vn: "0.1.407", sig: KEY_A, rc }, "Leo");
      assert.match(alert.body, /CHANGES how restrictions/);
      assert.match(alert.body, /was build 406/);
    }
  });
  it("warns when Okiddo Kids goes back to an older version", () => {
    const [alert] = updateAlerts({ ver: 406, vn: "0.1.406" }, { ver: 403, vn: "0.1.403", rc: false }, "Leo");
    assert.match(alert.title, /older version/);
  });
  it("warns when the signing key changes, with or without a version change", () => {
    const same = updateAlerts({ ver: 406, sig: KEY_A }, { ver: 406, sig: KEY_B }, "Leo");
    assert.equal(same.length, 1);
    assert.match(same[0].title, /different key/);
    const both = updateAlerts({ ver: 406, sig: KEY_A }, { ver: 1, sig: KEY_B }, "Leo");
    assert.equal(both.length, 2);
  });
  it("ignores an unreadable key", () => {
    assert.deepEqual(updateAlerts({ ver: 406, sig: KEY_A }, { ver: 406, sig: "" }, "Leo"), []);
  });
});
