# Changelog

All notable changes to Advaita GranthaaH. Newest first.

## Unreleased — 1.0.38-beta

### Reading (Android)
- **Reset buttons** beside **Text size** (18) and **Line spacing** (1.55): a clockwise arrow sits immediately after the value, dimmed/disabled at the default, and one tap restores it — the same pattern as the sepia-warmth reset. The defaults are now named constants (`DEFAULT_FONT_SIZE`, `DEFAULT_LINE_SPACING`) shared by the reader and the settings store.

## v1.0.37 — 2026-12-09

### Reading
- **Continuous, jerk-free scrolling across chapters** on macOS, Windows and Android: one flat list of all content with inline chapter headings; the sidebar/TOC, chapter/pada pills and active highlight follow the scroll. No sentinels, no auto-advance, no boundary jumps.
- **Android Phase 1 reading UI**: merged top bar, immersive bottom bar, tap zones, opt-in volume-key paging, keep-screen-on, orientation lock, in-reader brightness, one Settings surface, and a bookmark sheet in the reader.
- **Continue resumes the exact verse** (book + chapter + entry), not the chapter start.
- Sepia warmth **reset beside the value**; page-turn animation is **off by default**.

### Copy & save
- Short press copies the **visible text**.
- Long press offers scopes: whole mantra, mantra + selected commentary, the whole **pada/brahmana**, and the whole **adhyaya/khanda** — labelled with the text's own division word.
- Oversized copies offer a **smaller scope** or **Save as .txt** (Android document picker, no new permission).

### macOS & Windows
- macOS: in-app **stable-channel updater** (SHA-256 verified), UI language switch, sepia/light/dark themes, grouped reader toolbar, sidebar footer.
- Windows: WPF parity with the macOS reader — language switch, continuous scroll, sidebar follow, bookmark/copy behavior.
- Both: Devanagari typography, offline SQLite corpus, zero network at runtime.

### Infrastructure
- Unified release workflow (macOS universal DMG, Windows installer, Android APK) with `SHA256SUMS.txt` and automatic Homebrew cask bump.
- Gradle build cache + parallel builds; beta workflow cancels superseded runs.
