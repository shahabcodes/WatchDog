const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const { offsetMinutes, zoneLabel } = require("../lib/zone");

describe("offsetMinutes", () => {
  it("is 0 for UTC", () => {
    assert.equal(offsetMinutes("UTC"), 0);
    assert.equal(offsetMinutes("Etc/UTC"), 0);
  });
  it("reads positive, fractional and negative offsets (zones without DST)", () => {
    assert.equal(offsetMinutes("Asia/Dubai"), 240);
    assert.equal(offsetMinutes("Asia/Kolkata"), 330);
    assert.equal(offsetMinutes("Asia/Kathmandu"), 345);
    assert.equal(offsetMinutes("Pacific/Marquesas"), -570);
  });
  it("is null for an unknown zone", () => {
    assert.equal(offsetMinutes("Not/AZone"), null);
    assert.equal(offsetMinutes("garbage"), null);
  });
});

describe("zoneLabel", () => {
  it("keeps the city and replaces underscores", () => {
    assert.equal(zoneLabel("Asia/Dubai"), "Dubai");
    assert.equal(zoneLabel("America/New_York"), "New York");
    assert.equal(zoneLabel("America/Argentina/Buenos_Aires"), "Buenos Aires");
    assert.equal(zoneLabel("UTC"), "UTC");
  });
  it("handles empty input", () => {
    assert.equal(zoneLabel(""), "");
    assert.equal(zoneLabel(null), "");
  });
});
