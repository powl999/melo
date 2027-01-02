#!/usr/bin/env bash
# Downloads the Android Auto CarService certificate/key pair from
# iscle/android-auto-certificates into the local, gitignored .aa-key/ dir.
# Legal reason: these files must never be committed to the repository.
set -euo pipefail

REPO="iscle/android-auto-certificates"
BRANCH="main"
SRC_DIR="android-auto/latest"
DEST="$(cd "$(dirname "$0")/.." && pwd)/.aa-key"
RAW_BASE="https://raw.githubusercontent.com/${REPO}/${BRANCH}/${SRC_DIR}"

mkdir -p "$DEST"

for f in certificate.pem private-key.pem identity.p12 metadata.json; do
  echo "fetching ${SRC_DIR}/${f}"
  curl -fsSL "${RAW_BASE}/${f}" -o "${DEST}/${f}"
done

# Sanity check: certificate and key must exist and the cert must be readable.
openssl x509 -in "${DEST}/certificate.pem" -noout >/dev/null || {
  echo "ERROR: certificate.pem is not a valid certificate" >&2
  exit 1
}

echo "done: keys in ${DEST} (gitignored, do not commit)"