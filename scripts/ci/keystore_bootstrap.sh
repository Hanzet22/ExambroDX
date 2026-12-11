#!/usr/bin/env bash
# Generates the release keystore on a CI runner and encrypts it into the
# repository with the EXAMBRODX_PASSPHRASE secret. The plaintext keystore and
# its random passwords exist only inside a temporary runner directory and are
# never printed, uploaded, or committed.
set -euo pipefail

if [ -z "${EXAMBRODX_PASSPHRASE:-}" ]; then
  echo "::error::EXAMBRODX_PASSPHRASE is empty; refusing to generate an unrecoverable keystore."
  exit 1
fi

bundle_dir=$(mktemp -d)
trap 'rm -rf "$bundle_dir"' EXIT

store_password=$(openssl rand -hex 24)
key_password=$(openssl rand -hex 24)

keytool -genkeypair -v \
  -keystore "$bundle_dir/exambrodx-release.keystore" \
  -alias exambrodx \
  -keyalg RSA -keysize 2048 -validity 10950 \
  -storetype PKCS12 \
  -storepass "$store_password" \
  -keypass "$key_password" \
  -dname "CN=ExambroDX, OU=ExambroDX, O=ExambroDX, L=Dumai, ST=Riau, C=ID"

python3 - "$bundle_dir" "$store_password" "$key_password" <<'PY'
import json
import sys

bundle_dir, store_password, key_password = sys.argv[1:4]
with open(f"{bundle_dir}/credentials.json", "w", encoding="utf-8") as handle:
    json.dump(
        {
            "key_alias": "exambrodx",
            "store_password": store_password,
            "key_password": key_password,
        },
        handle,
    )
PY

mkdir -p keystore
tar -czf - -C "$bundle_dir" exambrodx-release.keystore credentials.json |
  openssl enc -aes-256-cbc -salt -pbkdf2 -iter 600000 \
    -pass env:EXAMBRODX_PASSPHRASE \
    -out keystore/exambrodx-release.keystore.enc

echo "Encrypted keystore bundle written to keystore/exambrodx-release.keystore.enc"
ls -la keystore
