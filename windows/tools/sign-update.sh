#!/usr/bin/env bash
# Signs an Okiddo Kids for Windows release so the installed app will accept it.
#
#   tools/sign-update.sh <private-key.pem> <version> <OkiddoKidsSetup.exe> <download-url> > manifest.json
#
# <private-key.pem> is the secret half of the update key (never in this repo).
# Put the resulting manifest.json where OKIDDO_UPDATE_URL points, and the .exe
# where <download-url> points. The app checks the signature with the public half
# (tools/update-key.public.txt) built into it as OKIDDO_UPDATE_KEY, and installs
# the file only when the signature and the SHA-256 match. Make a key pair with:
#
#   openssl ecparam -name prime256v1 -genkey -noout -out private-key.pem
#   openssl ec -in private-key.pem -pubout -conv_form uncompressed -outform DER \
#     | tail -c 65 | base64 -w0 > tools/update-key.public.txt
#
# Check a manifest before publishing it:
#   cargo run -p okiddo-guard --example verify_update -- "$(cat tools/update-key.public.txt)" manifest.json
set -euo pipefail

key=${1:?private key pem}; version=${2:?version}; file=${3:?setup exe}; url=${4:?download url}
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "version must be N.N.N" >&2; exit 2; }

sha=$(openssl dgst -sha256 -binary "$file" | xxd -p -c256)
sig=$(printf 'okiddo-kids-windows\n%s\n%s' "$version" "$sha" \
  | openssl dgst -sha256 -sign "$key" | base64 -w0)

printf '{"version":"%s","file":"%s","sha256":"%s","signature":"%s"}\n' \
  "$version" "$url" "$sha" "$sig"
