# Bundled Font Attribution and License Audit

The font collection is stored under assets/fonts/. This document records the license files inspected in the repository at the time of review.

| Family folder | License file | Observed license | Audit status |
|---|---|---|---|
| Amarna Full | OFL.txt | SIL Open Font License 1.1 | License text present |
| Old Newspaper Full | OFL.txt | SIL Open Font License 1.1 | Fontesk lists designer Daniił Jakowlew and OFL; bundled notice still lacks a copyright header |
| Orbix Full | LICENSE | SIL Open Font License 1.1 | License text present; Reserved Font Name is Orbix |
| Paperlogy Full | OFL.txt | SIL Open Font License 1.1 | Replaced incomplete local copy with the exact upstream OFL notice; copyright: The PAPERLOGY Authors (2024) |
| SimpleX Sans Full | OFL.txt | SIL Open Font License 1.1 | License text present |
| Toronto Full | OFL.txt | SIL Open Font License 1.1 | Attribution completed from upstream author/source; no Reserved Font Name is specified in the upstream notice |
| hs_lunaobscura | LICENSE.txt | SIL Open Font License 1.1 | License text present |

## Toronto upstream verification
- Author/source: Carter Teranes, original repository https://github.com/carterteranes/Toronto and portfolio https://carterteranes.com/toronto.html.
- GitHub repository metadata identifies the project license as SIL Open Font License 1.1.
- The upstream OFL.txt contained unfilled template fields. The bundled copy now replaces those placeholders with the author and 2025 source attribution; no Reserved Font Name is specified in the upstream notice.
- The font files are the same OTF/WOFF/WOFF2 formats and content tracked in the upstream repository. Keep the OFL text with all redistributed copies.

## Redistribution rules
- Keep each font family's original license and copyright notices with the font files.
- Do not sell the font software by itself.
- Do not relicense OFL font software under the repository's AGPL license.
- Respect any Reserved Font Name when distributing modified font software.
- Keep upstream source URLs and version details with the family when known.
- This audit records the repository's current files; it is not legal advice or a substitute for verifying upstream provenance.

## Next maintenance action
Resolve Toronto's source and completed attribution, then add a verified upstream source/version record for the families whose current license files do not contain a complete copyright header.


## Additional upstream records
- Paperlogy: https://github.com/Freesentation/paperlogy — the bundled OFL notice is now copied from the upstream OFL license file, including its 2024 PAPERLOGY Authors copyright line.
- OldNewspaper Types: https://fontesk.com/oldnewspaper-types-font/ — publisher listing attributes the font to Daniił Jakowlew and identifies OFL. The local license file has the OFL text but no completed copyright header; retain this as an attribution follow-up until the designer's own release notice is confirmed.
