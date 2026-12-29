// Pure push helpers (no Firebase dependencies, unit-tested in test/push.test.js).

/** Whether the child's app reports its build number, so it handles data messages itself. */
function drawsOwnAlerts(child) {
  const guard = child && child.device && child.device.guard;
  const ver = guard && guard.ver;
  return typeof ver === "number" && Number.isFinite(ver) && ver > 0;
}

/** The "turn this on" push for the child: data-only when the app draws it itself. */
function permissionMessage(tokens, permission, label, dataOnly) {
  if (dataOnly) {
    return { tokens, data: { type: "permission", permission }, android: { priority: "high" } };
  }
  return {
    tokens,
    notification: {
      title: "Action needed",
      body: `Your family asked you to turn on ${label}. Tap to fix it.`,
    },
    data: { type: "permission", permission },
    android: { priority: "high", notification: { channelId: "permission_requests" } },
  };
}

module.exports = { drawsOwnAlerts, permissionMessage };
