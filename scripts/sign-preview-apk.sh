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
java -jar "$jar" sign --ks "$keydir/preview.p12" --ks-type PKCS12 \
  --ks-key-alias tabs-lite-preview --ks-pass "file:$keydir/password" \
  --key-pass "file:$keydir/password" --v4-signing-enabled false \
  --out "$tmp/signed.apk" "$input"
result="$(java -jar "$jar" verify --verbose --print-certs "$tmp/signed.apk")"
printf '%s\n' "$result"
mapfile -t digests < <(printf '%s\n' "$result" | sed -nE 's/^(Signer #[0-9]+|V[0-9.]+ Signer:) certificate SHA-256 digest: //p' | sort -u)
[[ "$(printf '%s\n' "$result" | grep -c '^Number of signers: 1$')" == 1 && ${#digests[@]} -eq 1 && "${digests[0],,}" == "$expected" ]] ||
  { echo "Unexpected APK signing certificate" >&2; exit 1; }
mv "$tmp/signed.apk" "$output"
echo "Verified signed APK: $output"
