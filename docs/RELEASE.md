# ExambroDX Release Guide

How to cut a production release of the student application to GitHub Releases.
Everything can be done from a phone browser — no PC required.

## One-time setup: release signing (phone-only flow)

Releases must be signed or devices will refuse to install the APK. The signing
key is generated on a GitHub Actions runner, encrypted with a passphrase only
you know, and committed to the repository as an encrypted bundle. The
plaintext keystore never leaves the runner.

### 1. Create the release passphrase secret

Open the repository on your phone:
`Settings > Secrets and variables > Actions > New repository secret`

- **Name:** `EXAMBRODX_RELEASE_PASSPHRASE`
- **Value:** a long passphrase you invent (use your password manager's
  generator)

**This passphrase is the single root secret.** Losing it makes the encrypted
keystore permanently unusable, which means future app updates can no longer be
signed with the same key. Save it in your password manager immediately.

### 2. Run the Keystore bootstrap workflow

`Actions > Keystore bootstrap > Run workflow` (branch: `main`).

The workflow:
1. generates a fresh 2048-bit RSA keystore with random internal passwords,
2. encrypts keystore + credentials into `keystore/exambrodx-release.keystore.enc`
   using your passphrase (AES-256-CBC, PBKDF2, 600000 iterations),
3. opens a pull request containing only the encrypted bundle — merge it.

The workflow refuses to run if an encrypted keystore already exists. **Never
regenerate the release keystore**: Android treats a different signing key as a
different app, so existing installations could not update.

### 3. Cut the release

Confirm `main` is green on Android CI, then:

```bash
git tag v1.0.0
git push origin v1.0.0
```

(Or create the tag from the GitHub web UI:
`Releases > Draft a new release > Choose a tag`.)

The Release workflow then:
- decrypts the keystore bundle with your passphrase secret,
- builds the ARM64 `deviceStandard` release APK (R8 minified + resource
  shrunk) and the matching AAB,
- signs both,
- generates `SHA256SUMS.txt` integrity checksums,
- publishes a GitHub Release with all artifacts attached.

## Alternative setup: direct keystore secrets (requires a PC)

If you prefer to manage a keystore file yourself, generate one with
`keytool -genkeypair` and configure four repository secrets instead of the
passphrase flow:

| Secret | Value |
| --- | --- |
| `EXAMBRODX_KEYSTORE_BASE64` | `base64 -w 0 exambrodx-release.keystore` output |
| `EXAMBRODX_KEYSTORE_PASSWORD` | Keystore password |
| `EXAMBRODX_KEY_ALIAS` | `exambrodx` (or your chosen alias) |
| `EXAMBRODX_KEY_PASSWORD` | Key password |

`app/build.gradle.kts` picks these up through the `EXAMBRODX_KEYSTORE_FILE`,
`EXAMBRODX_KEYSTORE_PASSWORD`, `EXAMBRODX_KEY_ALIAS` and
`EXAMBRODX_KEY_PASSWORD` environment variables. When both setups are present,
the direct keystore secrets take precedence.

Without any signing material the release build stays unsigned and the release
workflow publishes it as a **pre-release** with a warning instead of a
production release.

Note: PKCS#12 keystores do not support different store and key passwords —
keytool encrypts the key with the store password. The bootstrap flow shares
one random password between both, and the release workflow uses the store
password as the key password when reading the decrypted keystore.

## Verifying a download

```bash
sha256sum -c SHA256SUMS.txt
```

## Artifact matrix

| Artifact | Purpose |
| --- | --- |
| `app-device-standard-release.apk` | Installable student app, ARM64, Android 12+ |
| `app-device-standard-release.aab` | Play Store upload bundle |
| `SHA256SUMS.txt` | Integrity checksums for the artifacts above |

The `ci` ABI flavor (x86_64, GeckoView renderer, `.ci` application ID suffix)
and the Flutter `tools` diagnostics flavor are CI/diagnostic-only and are never
published as releases.

## Production readiness checklist

- [x] R8 minification and resource shrinking enabled for release builds
- [x] `allowBackup` disabled; no debuggable release build type
- [x] Single launcher entry (`crash-recovery` entry activity)
- [x] No device-admin or device-owner permissions anywhere
- [x] Zero-State Reset wipes app data after each exam session
- [x] Accessibility: WCAG 2.2 A/AA applicable criteria implemented (see
      `docs/ACCESSIBILITY_STANDARDS_MAPPING.md`)
- [x] Release gating documented in `docs/ACCESSIBILITY_STANDARDS_MAPPING.md`
- [ ] Release passphrase secret configured (step 1 above)
- [ ] Keystore bootstrap workflow run and its PR merged (step 2 above)
