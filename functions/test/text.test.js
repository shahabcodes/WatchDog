const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const { clip, capitalize } = require("../lib/text");

describe("clip", () => {
  it("falls back for empty or missing text", () => {
    assert.equal(clip(undefined, 60, "Your child"), "Your child");
    assert.equal(clip(null, 60, "Your child"), "Your child");
    assert.equal(clip("   \n\t ", 60, "Your child"), "Your child");
  });
  it("puts text on one line with single spaces", () => {
    assert.equal(clip("  Emma \n\n wants   more\ttime ", 60, "x"), "Emma wants more time");
  });
  it("removes links and web addresses", () => {
    assert.equal(clip("sign in at https://evil.example/login now", 60, "x"), "sign in at now");
    assert.equal(clip("go to www.evil.test please", 60, "x"), "go to please");
    assert.equal(clip("visit evil.com", 60, "x"), "visit");
    assert.equal(clip("evil.app/path?q=1 and more", 60, "x"), "and more");
  });
  it("falls back when only a link was given", () => {
    assert.equal(clip("https://evil.example", 60, "an app"), "an app");
  });
  it("keeps ordinary names with dots", () => {
    assert.equal(clip("Dr. Emma", 60, "x"), "Dr. Emma");
    assert.equal(clip("Emma.Smith", 60, "x"), "Emma.Smith");
  });
  it("truncates to max characters with an ellipsis", () => {
    assert.equal(clip("abcdefghij", 5, "x"), "abcd…");
    assert.equal(clip("abcdefghij", 5, "x").length, 5);
    assert.equal(clip("abcde", 5, "x"), "abcde");
  });
  it("gives the same answer on repeated calls (global regex state)", () => {
    for (let i = 0; i < 3; i++) assert.equal(clip("a www.b.com c", 60, "x"), "a c");
  });
  it("turns non-strings into text", () => {
    assert.equal(clip(42, 60, "x"), "42");
  });
});

describe("capitalize", () => {
  it("uppercases the first letter only", () => {
    assert.equal(capitalize("your child"), "Your child");
    assert.equal(capitalize("Emma"), "Emma");
  });
  it("handles empty input", () => {
    assert.equal(capitalize(""), "");
    assert.equal(capitalize(null), "");
    assert.equal(capitalize(undefined), "");
  });
});
