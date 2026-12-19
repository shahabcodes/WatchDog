#!/usr/bin/env bash
# Did this build change the code that applies or removes restrictions?
#
# Compares the commit being built with the last published release (the `latest`
# tag) and lists the changed files that decide what Shield blocks, who may remove
# a restriction, how the parent is alerted, and how releases are built and signed.
# This script and the workflow are on the list too, so weakening the check is
# itself reported.
#
# Prints the changed files, one per line (nothing = no restriction change).
# Usage: tools/release/restriction-check.sh [base-ref]   (default: latest)
# Exit code is always 0 unless git itself fails; a missing base counts as changed.
set -euo pipefail

BASE="${1:-latest}"

GUARDED=(
  child-app/src/main/kotlin/com/shahaabapps/shield/enforcement
  child-app/src/main/kotlin/com/shahaabapps/shield/feature/rules
  child-app/src/main/kotlin/com/shahaabapps/shield/install
  child-app/src/main/AndroidManifest.xml
  child-app/build.gradle.kts
  core/firebase/src/main/kotlin/com/shahaabapps/core/firebase/child
  core/firebase/src/main/kotlin/com/shahaabapps/core/firebase/rules
  core/model/src/main/kotlin/com/shahaabapps/core/model
  firebase/firestore.rules
  firebase/storage.rules
  functions/monitor.js
  functions/lib/update.js
  functions/pairing.js
  build-logic
  keystore
  tools/release
  .github
)

if ! git rev-parse --verify --quiet "$BASE^{commit}" >/dev/null; then
  echo "(no previous release to compare with: treated as a restriction change)"
  exit 0
fi

git diff --name-only "$BASE" HEAD -- "${GUARDED[@]}"
