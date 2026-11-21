#!/usr/bin/env bash
#
# Hands the app signing key (avaca-release) to Play App Signing, so Google Play signs with the same
# key as the GitHub releases and either can update the other. Run once, while creating the app.
#
# A new app starts out with keys Google generated (hybrid, quantum-ready signing). Play lets you
# swap in your own until a release reaches open testing or production — but every install made
# before the swap carries Google's signature, so do it before the first release of any kind:
#
#   Play Console → the app → Protected with Play → Play Store protection →
#   Manage Play app signing → "Change key" → export and upload a key from a Java keystore:
#   download pepk.jar and encryption_public_key.pem from that page, then
#
#       tools/play-export-key.sh ~/Downloads/pepk.jar ~/Downloads/encryption_public_key.pem
#
#   and upload the resulting ~/.avaca-signing/avaca-signing-key.zip on the same page. As the upload
#   key, give it ~/.avaca-signing/upload_certificate.pem: bundles are signed with avaca-upload.
#
# The passwords are read from keystore.properties and passed to pepk as arguments.
set -euo pipefail

PEPK="${1:?usage: $(basename "$0") path/to/pepk.jar path/to/encryption_public_key.pem}"
PEM="${2:?usage: $(basename "$0") path/to/pepk.jar path/to/encryption_public_key.pem}"
DIR="${AVACA_SIGNING_DIR:-$HOME/.avaca-signing}"
PROPS="$DIR/keystore.properties"
[ -f "$PROPS" ] || { echo "no $PROPS" >&2; exit 1; }

prop() { grep -E "^$1=" "$PROPS" | head -1 | cut -d= -f2-; }
STORE="$(prop storeFile)"
[ -f "$STORE" ] || STORE="$DIR/$(basename "$STORE")"
OUT="$DIR/avaca-signing-key.zip"

STUDIO_JBR="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
JAVA="java"
if [ -n "${JAVA_HOME:-}" ]; then JAVA="$JAVA_HOME/bin/java"; elif [ -d "$STUDIO_JBR" ]; then JAVA="$STUDIO_JBR/bin/java"; fi

"$JAVA" -jar "$PEPK" \
    --keystore="$STORE" \
    --alias="$(prop keyAlias)" \
    --keystore-pass="$(prop storePassword)" \
    --key-pass="$(prop keyPassword)" \
    --output="$OUT" \
    --include-cert \
    --rsa-aes-encryption \
    --encryption-key-path="$PEM"
chmod 600 "$OUT"
echo "==> $OUT"
