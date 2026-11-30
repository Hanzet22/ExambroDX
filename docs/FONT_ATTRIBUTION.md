# Bundled Font Attribution and License Audit

The font collection is stored under assets/fonts/. This document records the license files inspected in the repository at the time of review.

| Family folder | License file | Observed license | Audit status |
|---|---|---|---|
| Amarna Full | OFL.txt | SIL Open Font License 1.1 | License text present |
| Old Newspaper Full | OFL.txt | SIL Open Font License 1.1 | License text present; copyright header needs source confirmation |
| Orbix Full | LICENSE | SIL Open Font License 1.1 | License text present; Reserved Font Name is Orbix |
| Paperlogy Full | OFL.txt | SIL Open Font License 1.1 | License text present; copyright header needs source confirmation |
| SimpleX Sans Full | OFL.txt | SIL Open Font License 1.1 | License text present |
| Toronto Full | OFL.txt | SIL Open Font License 1.1 template | **Not cleared:** file still contains placeholder copyright and reserved-name fields |
| hs_lunaobscura | LICENSE.txt | SIL Open Font License 1.1 | License text present |

## Important Toronto exception
The current Toronto OFL.txt contains unresolved placeholders such as <dates>, <Copyright Holder>, and <Reserved Font Name>. Do not treat the family as legally cleared for redistribution until the original upstream source and completed license notice are verified. The file is preserved as supplied; it has not been silently edited.

## Redistribution rules
- Keep each font family's original license and copyright notices with the font files.
- Do not sell the font software by itself.
- Do not relicense OFL font software under the repository's AGPL license.
- Respect any Reserved Font Name when distributing modified font software.
- Keep upstream source URLs and version details with the family when known.
- This audit records the repository's current files; it is not legal advice or a substitute for verifying upstream provenance.

## Next maintenance action
Resolve Toronto's source and completed attribution, then add a verified upstream source/version record for the families whose current license files do not contain a complete copyright header.
