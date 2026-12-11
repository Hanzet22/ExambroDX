# .edx vs Exambro Ecosystem File Formats (Field Research)

Research into how real Indonesian exam apps package and deliver exam
questions, compared with ExambroDX's `.edx` (EDXPKG01) format.
Companion to `docs/EDX_FORMAT_V1.md`.

## Sources

- **Mung Exambro** (mrmung.com, released 25 Sep 2019): the archetypal
  Exambro-class app. It ships **no exam file at all** — it is a lock-down
  browser that opens a teacher-prepared URL (Google Form, Office 365 Form,
  UNBK-style app) typed or scanned via QR. Questions live server-side.
  <https://www.mrmung.com/2019/09/mung-exambro-exam-browser-untuk-ujian-online.html>
- **ExamBrowser variants** (e.g. `ahmadsolih/exambro`, "Exam Browser 2026 -
  Exambro" on Play Store): same URL+token model — QR payload is literally
  `https://link-ujian-anda.com|TOKEN2026`. The "non-flat" premium versions
  just let schools change the domain/URL. No question file format.
  <https://github.com/ahmadsolih/exambro>
- **Xhansga/exam** (web): exam distributed as a static `<id>.json` file, or
  compressed into the URL fragment. README openly notes the answer key sits
  in a JSON anyone can read. <https://github.com/Xhansga/exam>
- **mrizkiid-dev/exam-practice**: popular plaintext JSON convention:
  `{exam:{name,matkul,semester,prodi}, questions:[{id, question, options[],
  answer(index), explanation}]}` — widely copy-pasted by teachers with AI
  assistance. <https://github.com/mrizkiid-dev/exam-practice>
- **Legacy PHP/MySQL quiz convention**: `{"soal":[{id, topik, pertanyaan,
  a..d, jawaban}]}` — the oldest common shape.
- **CBT servers** (Bimasoft CBT, CBT TMF, e-ujian.id, SEVIMA, cbt-lab, CBT
  Indolat): teachers author in **Excel/CSV templates** with columns for
  question, options A–E, answer key, explanation, scoring weights
  (TKP-style per-option weights), media file references, and question
  groups (wacana). Import is Excel-first; cbt-lab also accepts .xlsx/.csv/.json.
  <https://docs.bimasoft.web.id/simulasi-mandiri/cbt-online/quick-start/>
  <https://github.com/styxtch/cbt-lab>

## Comparison

| Aspect | Exambro browsers (URL/token) | CBT servers (Excel import) | Community JSON (exam-practice, Xhansga) | **ExambroDX .edx** |
| --- | --- | --- | --- | --- |
| Delivery | URL / QR / token | Local/LAN server | Static JSON or URL fragment | Offline encrypted file |
| Question storage | Server-side | Server bank soal | Plaintext JSON | AES-256-GCM ZIP inside file |
| Answer key | Server-side | Excel column + scoring weights | **Plaintext in the file** | **Not yet in v1** (deliberate: no auto-scoring without a key) |
| Explanation field | Server-side | Excel column (`pembahasan`) | `explanation` | Not in v1 |
| Media (images/audio) | Server-side | File-name references | Rarely | Not in v1 |
| Question groups / wacana | Server-side | Excel sheet | No | Not in v1 |
| Integrity/confidentiality | Depends on server auth | Server admin only | None (README admits it) | PBKDF2-600k + AES-256-GCM, password never stored |
| Teacher authoring UX | Google Form / web | Excel template (familiar) | JSON editing (often via AI) | On-device dialogs (+ import-to-edit) |
| Offline exam possible | No (needs server/hosted form) | LAN only | Yes if file is local | **Yes, fully offline** |

## Key findings

1. **`.edx` is not "the same as other Exambro files" — nothing else in the
   ecosystem encrypts.** The dominant pattern is URL+token with questions
   server-side; the community JSON formats are plaintext with the answer key
   readable by students. `.edx`'s encrypted, offline, serverless model is
   unique in this ecosystem. That is a differentiator, not a compatibility gap.
2. **The ecosystem's real authoring lingua franca is Excel/CSV**, not files
   with exotic extensions. Teachers already think in columns: `pertanyaan`,
   `a–e`, `kunci`, `pembahasan`, `bobot`.
3. **Answer key + explanation are the biggest functional gap in .edx v1.**
   Every ecosystem format carries them (server-side or in-file). v1 omitted
   them deliberately because ExambroDX does not auto-score without a key, but
   a v2 with an optional encrypted `answerKey` section would enable local
   scoring while staying sealed against students (the key is inside the same
   password-protected package).
4. **JSON interop is cheap to add.** The exam-practice shape is a de facto
   standard; a mapper (`question`→`prompt`, `options[]`→`options`, 0-based
   `answer` index → v2 key, `explanation` → v2) would let teachers bring
   existing question banks into `.edx` in one tap.

## Recommendations (priority order)

1. **`.edx` v2: optional `answerKey` + `explanation`** — ✅ IMPLEMENTED.
   Encrypted with the rest of the package; enables local auto-scoring and
   matches every ecosystem format's capability set while keeping v1 packages
   readable (v2 fields optional in the validator; new packages write manifest
   `version: 2` and the inspector still accepts `version: 1`).
2. **Import mapper for the community JSON shape** (`exam`/`questions[]`)
   in the authoring screen — ✅ IMPLEMENTED (`CommunityExamJson`), including
   answer-index → encrypted answer key conversion and TRUE_FALSE detection.
3. **CSV/Excel template import** — biggest teacher-adoption win, matches CBT
   conventions (columns above); needs an .xlsx parser dependency or CSV-only
   first pass.
4. Media and wacana (question groups): defer until v2 stabilizes; both are
   server-side conventions that add package-size and validator complexity.
