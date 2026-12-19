// Alerts about which Shield is installed (pure, unit-tested in test/update.test.js).
// Shield reports its build number (ver), version name (vn), the SHA-256 of its
// signing certificate (sig) and whether the build changed the code that applies
// or removes restrictions (rc) in the plaintext device.guard map.

const text = (v) => (typeof v === "string" ? v.trim() : "");
const number = (v) => (typeof v === "number" && Number.isFinite(v) && v > 0 ? v : 0);

/**
 * The alerts for a change from guard [before] to guard [after], as {title, body}.
 * Nothing the first time a phone reports these fields: there is nothing to compare.
 */
function updateAlerts(before, after, childName) {
  const b = before || {};
  const a = after || {};
  const alerts = [];

  const oldSig = text(b.sig);
  const newSig = text(a.sig);
  if (oldSig && newSig && oldSig !== newSig) {
    alerts.push({
      title: `Shield on ${childName}'s phone is signed with a different key`,
      body: `The Shield app on ${childName}'s phone was replaced by one signed with a different key. ` +
        "Unless you approved a new signing key, it may be a modified copy. Ask what was installed.",
    });
  }

  const oldVer = number(b.ver);
  const newVer = number(a.ver);
  if (oldVer && newVer && oldVer !== newVer) {
    const name = text(a.vn) || `build ${newVer}`;
    const was = text(b.vn) || `build ${oldVer}`;
    if (newVer < oldVer) {
      alerts.push({
        title: `Shield on ${childName}'s phone went back to an older version`,
        body: `Shield went from ${was} back to ${name}. That only happens if Shield was removed and ` +
          "installed again. Ask why.",
      });
    } else {
      alerts.push({
        title: `Shield was updated on ${childName}'s phone`,
        body: a.rc === false
          ? `Shield is now version ${name} (was ${was}). This update does not change how restrictions work.`
          : `Shield is now version ${name} (was ${was}). This update CHANGES how restrictions are applied ` +
            "or removed. Ask what changed before you trust it.",
      });
    }
  }
  return alerts;
}

module.exports = { updateAlerts };
