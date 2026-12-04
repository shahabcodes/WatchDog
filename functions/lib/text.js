// Pure text helpers for push notifications (no Firebase dependencies, unit-tested
// in test/text.test.js).

// Links and web addresses in child-supplied text: a push that says "sign in at
// <link>" would look like it came from Watch Dog.
const LINK_RE = /(https?:\/\/|www\.)\S+|\S+\.(com|net|org|io|app|link|xyz|me|co|info|site|online|ly|gl|page|dev|example)(\/\S*)?(?=\s|$)/gi;

/** Child-supplied text going into a push: one line, no links, at most [max] characters. */
function clip(value, max, fallback) {
  const text = String(value || "").replace(LINK_RE, "").replace(/\s+/g, " ").trim();
  if (!text) return fallback;
  return text.length > max ? text.slice(0, max - 1) + "…" : text;
}

/** "your child" → "Your child", for the start of a title. */
function capitalize(text) {
  const t = String(text || "");
  return t.charAt(0).toUpperCase() + t.slice(1);
}

module.exports = { LINK_RE, clip, capitalize };
