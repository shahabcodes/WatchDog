// Pure time-zone helpers (no Firebase dependencies, unit-tested in
// test/zone.test.js).

/** Current UTC offset of an IANA zone in minutes, or null if unknown. */
function offsetMinutes(zone) {
  try {
    const part = new Intl.DateTimeFormat("en-US", { timeZone: zone, timeZoneName: "longOffset" })
      .formatToParts(new Date()).find((x) => x.type === "timeZoneName");
    const m = /GMT([+-])(\d{2}):(\d{2})/.exec(part ? part.value : "");
    if (!m) return part && part.value === "GMT" ? 0 : null;
    return (m[1] === "-" ? -1 : 1) * (Number(m[2]) * 60 + Number(m[3]));
  } catch (e) {
    return null;
  }
}

/** A short, readable zone name: "Asia/Dubai" → "Dubai". */
function zoneLabel(zone) {
  return String(zone || "").split("/").pop().replace(/_/g, " ");
}

module.exports = { offsetMinutes, zoneLabel };
