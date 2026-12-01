# ExambroDX EDX Package Format — Version 1

**Extension:** `.edx`  
**Container identifier:** `EDXPKG01`  
**Status:** Encrypted package format with structured exam-question payload

## 1. Purpose

An EDX file is a standalone encrypted examination package. It is not a renamed ZIP file: the ZIP payload is encrypted in full and is not directly browsable by archive tools.

## 2. Binary envelope

| Offset | Length | Field |
|---:|---:|---|
| 0 | 8 bytes | ASCII magic `EDXPKG01` |
| 8 | 16 bytes | Cryptographically random PBKDF2 salt |
| 24 | 12 bytes | Cryptographically random GCM nonce |
| 36 | Remaining | AES-GCM ciphertext followed by 16-byte authentication tag |

The fixed header is authenticated as AES-GCM additional authenticated data (AAD). A reader must reject unknown magic, truncated input, unsupported versions, invalid authentication tags, and oversized packages.

## 3. Cryptography

- Cipher: AES-256-GCM (`AES/GCM/NoPadding`).
- Authentication tag: 128 bits.
- Nonce: 96 bits, generated independently for each package.
- Key derivation: PBKDF2-HMAC-SHA256, 600,000 iterations, 256-bit output.
- Salt: 128 bits from the platform cryptographically secure random generator.
- Password: minimum 12 characters in the initial Android authoring UI.
- Password encoding before PBKDF2: Unicode NFC normalization followed by UTF-8 encoding.
- The password is never persisted by ExambroDX. The derived key is not stored in the file.
- The same password must not be reused as an application login credential.

The format version fixes KDF parameters for v1. Future KDF or cipher changes require a new format version or an explicitly versioned header; readers must not silently guess parameters.

## 4. Encrypted ZIP payload

Version 1 currently contains:
- `manifest.json`: format identifier, version, title, description, encryption label, and creation timestamp.
- `exam/questions.json`: UTF-8 JSON document containing exam metadata and the ordered question list.

The full ZIP is encrypted before it is written to the .edx file. The importer decrypts in memory, validates the manifest with a strict JSON parser, authenticates the fixed header as GCM AAD, rejects unsafe paths, directory entries, duplicate entries, and unknown entry names, and enforces package and expanded-entry size limits. Both required entries must be present. It does not extract archive paths to shared storage.

## 5. Current application behavior

- Create: creates an encrypted v1 manifest package and saves it through Android's Storage Access Framework.
- Import: selects a `.edx` file, requests its password, authenticates the GCM tag, and validates the manifest.
- The native authoring UI supports optional instructions, an optional 1–1,440 minute time limit, and single-choice, multiple-choice, true/false, and short-answer questions. Authors can mark questions required or optional and assign 1–100 points per question. Multiple questions can be included in one package. Choice questions accept 2–10 options; true/false uses two fixed options; short-answer has no options.
- Import authenticates and decrypts the package locally, validates the manifest and question document, and rejects packages that contain no startable questions.
- The native exam session does not write responses to durable app storage or upload them. Compose saved-instance state may restore an active session during normal Android Activity recreation, but it is not a durable submission record and is not guaranteed after force-stop or reboot. Its optional countdown uses Android's monotonic elapsed-realtime clock, so changing the wall clock does not extend the session. The app does not calculate a score because v1 packages do not carry an answer key.
- The authoring and import flows use Android's Storage Access Framework. Passwords are requested per operation and are not stored by the app.

## 6. Security boundaries

AES-GCM detects modification and authenticates encrypted content, but does not provide sender identity, prevent password sharing, or make a compromised device trustworthy. Password strength remains important because offline guessing is possible against a copied package. Do not place exam answers or sensitive student data in the current placeholder package. A future signed-package / organizer-key design requires a separate threat model and key-distribution decision.

## 7. Compatibility

Implementations must preserve the exact header layout, AAD bytes, KDF parameters, ZIP entry names, UTF-8 encoding, and manifest version rules. Unsupported versions must fail closed with a user-visible explanation.

## Question document schema

`exam/questions.json` is serialized using UTF-8 JSON. Its top-level fields are `title`, `description`, `instructions`, optional `durationSeconds`, and `questions`. Each question has a unique `id`, `prompt`, `type`, `options`, `required`, and `points`. Question types are `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TRUE_FALSE`, and `SHORT_ANSWER`. Single- and multiple-choice questions require 2–10 unique options. True/false questions require exactly two options in `True`, `False` order. Short-answer questions must not contain options. The validator limits packages to 100 questions, prompt text to 4,000 characters, option text to 500 characters, and points to 1–100. A v1 package must contain exactly the supported `manifest.json` and `exam/questions.json` entries. Missing or unknown entries are rejected.
