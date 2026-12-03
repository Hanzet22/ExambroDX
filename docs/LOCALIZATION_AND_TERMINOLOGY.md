# ExambroDX Localization and Terminology Standard

## Supported app locales

| App locale (BCP 47) | Language | DeepL target code |
|---|---|---|
| `en-US` | English (United States) | `EN-US` |
| `en-GB` | English (United Kingdom) | `EN-GB` |
| `id-ID` | Bahasa Indonesia | `ID` |
| `ms-MY` | Bahasa Melayu (Malaysia) | `MS` |

App locale tags and translation-provider language codes are different systems. DeepL uses `MS` for Malay; `MY` is not its Malay target code. The app locale remains `ms-MY`.

## Dictionary and terminology authorities

1. **Bahasa Melayu (Malaysia):** Dewan Bahasa dan Pustaka (DBP), *Kamus Dewan Perdana*, Kamus DBP, and PRPM for definitions, spelling, and terminology.
   - https://kamus.dbp.gov.my/kandungan/pengenalan
   - https://prpm.dbp.gov.my/
2. **Bahasa Indonesia:** *Kamus Besar Bahasa Indonesia* (KBBI Daring), Badan Pengembangan dan Pembinaan Bahasa.
   - https://kbbi.kemdikbud.go.id/
3. **English:** Cambridge Dictionary and Oxford English dictionaries for lexical meaning and usage; official Android/Google documentation for Android-specific technical terms.
   - https://dictionary.cambridge.org/
   - https://www.oed.com/
   - https://www.oxfordlearnersdictionaries.com/
4. **Regional English:** maintain separate US and UK style checks. Do not mix regional spelling or vocabulary in one locale.

DBP's official Kamus DBP portal describes *Kamus Dewan Perdana* as a comprehensive contemporary Malay reference. KBBI is the Indonesian lexical authority for Indonesian wording. Machine translation is a draft, not a dictionary authority.

## Localization rules

- Translate intent, not word order. Prefer concise, familiar labels suitable for a mobile interface.
- Maintain one approved term per concept in each locale. Record alternatives and rejected terms.
- Preserve product names, protocol names, code identifiers, URLs, User-Agent strings, file extensions, and exam-authored content.
- Never translate or paraphrase question prompts, options, instructions, diagrams, or colour-coded stimuli supplied inside an exam package or remote exam page.
- Language selection is independent of appearance and accessibility preferences.
- Keep language switching local and deterministic; do not silently change the Android system language.
- Check text expansion, line wrapping, screen-reader pronunciation, focus order, and 200% font scaling for all locales.
- Keep EN-US and EN-GB separate even where a string is identical.

## Terminology seed list

| Concept | EN-US | EN-GB | ID | MS-MY |
|---|---|---|---|---|
| Home | Home | Home | Beranda | Laman Utama |
| Settings | Settings | Settings | Pengaturan | Tetapan |
| Exam | Exam | Examination (context dependent) | Ujian | Peperiksaan |
| Exam link | HTTPS exam link | HTTPS exam link | Tautan ujian HTTPS | Pautan peperiksaan HTTPS |
| File | File | File | Berkas | Fail |
| Scan QR | Scan QR | Scan QR | Pindai QR | Imbas QR |
| Device requirements | Device Requirements | Device Requirements | Persyaratan Perangkat | Keperluan Peranti |
| Website data | Website data | Website data | Data situs web | Data laman web |
| Clear | Clear | Clear | Hapus | Padam |

This is an initial terminology baseline, not a claim that every string has been reviewed by native-language specialists. Verify context-sensitive terms against the relevant dictionary and product workflow before release.

## Translation workflow

1. Draft the source meaning in clear English.
2. Check the target-language term in DBP/Kamus Dewan/PRPM or KBBI; check English regional usage separately.
3. Use DeepL as a translation draft only. Confirm the supported target code first.
4. Review meaning, register, and context manually against the dictionary and Android UI.
5. Record approved terminology in version control.
6. Run locale regression, TalkBack, text scaling, and layout checks.
7. Never use machine translation to rewrite exam content.

## DeepL account limitation

The connected DeepL account supports text translation, but glossary management and custom style rules require DeepL Pro. Do not claim that a DeepL glossary is active. Keep the approved terminology table in version control and apply it during human review until a glossary-capable account is available.

## Evidence and review notes

- Microsoft localization style guides identify DBP/Kamus Dewan and KBBI as normative references for Malay and Indonesian localization, and recommend clear, concise, context-aware UI language rather than literal translation.
- Research on machine-translated Android UI and multilingual app usability indicates that translation quality and terminology choices can affect user experience. Automated output should be treated as a draft and validated with target users.
- A Malay adaptation/validation study of the mHealth App Usability Questionnaire used independent forward translation, harmonization, expert review, target-user face validation, and reliability testing. Its healthcare instrument is not directly transferable to an exam browser, but the review process is a useful model.


## Evidence and validation requirements

The UI implementation uses four independently selectable locales: `en-US`, `en-GB`, `id-ID`, and `ms-MY`. DeepL target codes are `EN-US`, `EN-GB`, `ID`, and `MS`; `MY` is not the Malay target code. Machine translation is a drafting aid only. Every app-owned string must be reviewed in context by a fluent reviewer before release.

Research informing this policy:

- Qin et al., *How Does Machine Translated User Interface Affect User Experience? A Study on Android Apps* (2017), DOI: [10.1109/ESEM.2017.58](https://doi.org/10.1109/ESEM.2017.58). The study reports misleading labels and flawed task sequences in some machine-translated Android interfaces.
- Guerberof-Arenas, Moorkens & O'Brien, *The impact of translation modality on user experience* (2021), DOI: [10.1007/s10590-021-09267-z](https://doi.org/10.1007/s10590-021-09267-z). Released translations outperformed unedited machine translations for efficiency and satisfaction in a desktop word-processing study; the population and product differ from ExambroDX.
- Marzuki et al., *Translation, Cross-Cultural Adaptation, and Validation of the Malay Version of the System Usability Scale Questionnaire for the Assessment of Mobile Apps* (2018), DOI: [10.2196/10308](https://doi.org/10.2196/10308). The Malay adaptation used forward/back translation, reconciliation, expert review, user face validation and reliability testing.
- Mustafa et al., *Malay Version of the mHealth App Usability Questionnaire (M-MAUQ): Translation, Adaptation, and Validation Study* (2021), DOI: [10.2196/24457](https://doi.org/10.2196/24457). This health-app instrument study is not a direct exam-browser evaluation; its translation-validation method is useful as a process reference.
- Android Developers, [Localize your app](https://developer.android.com/guide/topics/resources/localization) and [Test your app's accessibility](https://developer.android.com/tools/testing/testing_accessibility.html). Locale correctness and accessibility require both automated checks and device/user testing.

Exam-authored questions, options, instructions, diagrams, and stimuli remain unchanged by app localization. Only ExambroDX-owned chrome, controls, status text, and explanatory copy are localized.
