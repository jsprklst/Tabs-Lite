#!/usr/bin/env bash
# Sign a downloaded preview APK locally. Never upload the private signing key.
set -euo pipefail
umask 077
if [[ $# != 3 ]]; then
  echo "Usage: bash scripts/sign-preview-apk.sh INPUT_APK APKSIGNER_JAR OUTPUT_APK" >&2
  exit 2
fi
input="$1"
jar="$2"
output="$3"
keydir="${TABSLITE_SIGNING_DIR:-$HOME/.local/share/tabs-lite-preview-signing}"
scriptdir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
expected="$(tr -d '[:space:]' < "$scriptdir/preview-cert.sha256")"
[[ "$expected" =~ ^[0-9a-f]{64}$ ]]
test -s "$input"
test -s "$jar"
test -s "$keydir/preview.p12"
test -s "$keydir/password"
test -s "$keydir/preview.cer"
actual_cert="$(sha256sum "$keydir/preview.cer" | cut -d' ' -f1)"
[[ "$actual_cert" == "$expected" ]] || { echo "Wrong signing certificate" >&2; exit 1; }
[[ ! -e "$output" ]] || { echo "Output already exists; refusing to overwrite" >&2; exit 1; }
mkdir -p "$(dirname "$output")"
tmp="$(mktemp -d "$(dirname "$output")/.preview-sign-XXXXXXXX")"
trap 'rm -rf "$tmp"' EXIT
# apksigner consumes separate password lines per source; use a distinct private file.
cp "$keydir/password" "$tmp/key-password"
java -jar "$jar" sign --ks "$keydir/preview.p12" --ks-type PKCS12 \
  --ks-key-alias tabs-lite-preview --ks-pass "file:$keydir/password" \
  --key-pass "file:$tmp/key-password" --v4-signing-enabled false \
  --out "$tmp/signed.apk" "$input"
result="$(java -jar "$jar" verify --verbose --print-certs "$tmp/signed.apk")"
printf '%s\n' "$result"
# Current SDK tools label v3 signers by scheme; older ones use "Signer #1".
# Require a single signer and compare the unique certificate digest(s).
grep -qx 'Number of signers: 1' <<< "$result" ||
  { echo "Unexpected signer count" >&2; exit 1; }
mapfile -t digests < <(printf '%s\n' "$result" | sed -nE 's/^(Signer #[0-9]+|V[0-9.]+ Signer:)[[:space:]]+certificate SHA-256 digest: ([0-9a-fA-F]{64})$/\2/p' | tr '[:upper:]' '[:lower:]' | sort -u)
[[ ${#digests[@]} -eq 1 && "${digests[0]}" == "$expected" ]] ||
  { echo "Unexpected APK signing certificate" >&2; exit 1; }
mv "$tmp/signed.apk" "$output"
echo "Verified signed APK: $output"
