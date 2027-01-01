// What a child's device is, as it says itself in the plaintext device.guard map
// (pure, unit-tested in test/device.test.js). Only changes words, and how long a
// computer that said it was being switched off may stay silent.

const HOUR = 60 * 60 * 1000;
/** A phone is always on: three hours of silence are worth telling. */
const STALE_MS = 3 * HOUR;
/** A computer that said it was being switched off is told about after three days. */
const OFF_STALE_MS = 72 * HOUR;

const isComputer = (guard) => !!guard && guard.kind === "computer";

/** "computer", or "phone" for everything else. */
const wordOf = (guard) => (isComputer(guard) ? "computer" : "phone");

/** What the app needs to say an alert about a computer in its own language. */
const extraOf = (guard) => (isComputer(guard) ? { device: "computer" } : {});

/** A computer that said it is being switched off, put to sleep or signed out of. Never true for a phone. */
const saidOff = (guard) => isComputer(guard) && guard.off === true;

/** Whether a device silent for [silentMs] is worth an alert; [off] is what it last said (saidOff). */
const isStale = (silentMs, off) => silentMs >= (off === true ? OFF_STALE_MS : STALE_MS);

module.exports = { STALE_MS, OFF_STALE_MS, isComputer, wordOf, extraOf, saidOff, isStale };
