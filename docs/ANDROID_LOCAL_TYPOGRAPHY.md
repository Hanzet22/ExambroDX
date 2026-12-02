# Android bundled typography

All seven bundled font families are packaged as Android resources under `app/src/main/res/font` and work offline without Google Fonts, a CDN, or runtime downloads.

## Available families
- **SimpleX Sans** — default native UI font.
- **Amarna** — regular, thin through bold weights, plus matching italic styles.
- **Paperlogy** — nine static weights from Thin through Black.
- **Old Newspaper** — decorative display face; use selectively.
- **Orbix** — geometric display face; use selectively.
- **Toronto** — display face.
- **HS Luna Obscura** — display face.

The native interface exposes a **Typography** setting. The selected family is saved in local app preferences and applied to native TextView-based controls. The embedded Android System WebView is intentionally not restyled: exam pages own their typography and may load their own remote assets. This local font integration does not imply that third-party exam websites are CDN-free.

## Resource and licensing notes
The original font packages and their license/attribution files remain under `assets/fonts`. Android resource copies are byte-identical references to the source font blobs. Each family retains its applicable upstream license; fonts are not relicensed under the app's AGPL license. Old Newspaper's copyright-header verification remains an attribution follow-up documented in `docs/FONT_ATTRIBUTION.md`.

## Build impact
Paperlogy contains nine large static TTF weights and increases APK size. If APK size becomes a concern, consider Android downloadable-font alternatives only if the no-network requirement changes; do not silently replace these bundled assets with a remote font provider.
