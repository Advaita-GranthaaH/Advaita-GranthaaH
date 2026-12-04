# प्रस्थानत्रयी (Prasthana Trayi) — Offline Android Reader

Offline Android reader (`com.prasthanatrayi.reader`) for the **Prasthana Trayi** with **Moola Mantra/Sutra/Shloka**, **Sri Shankara Bhashya**, and **Anandagiri Teeka** (*Nyayanirnaya* + *Ratnaprabha* for Brahma Sutras), sourced at build time from [Advaita Sharada (Sringeri)](https://advaitasharada.sringeri.net/).

## Features

- **100% Offline**: Zero network permissions; all 13 texts (10 Principal Upanishads with Kena Pada & Vakya, 4-chapter Brahma Sutras, and Bhagavad Gita) are bundled inside the APK.
- **Brahma Sutras Dual Commentary**: Switch/toggle between **रत्नप्रभा (Ratnaprabha)** (default) and **न्यायनिर्णयः (Anandagiri)** alongside Moola and Shankara Bhashya.
- **Hamburger Side Drawer Navigator (`☰`)**: Full-height side drawer for jumping directly to any Chapter, Pada / Brahmana / Valli / Khanda / Anuvaka, Adhikaranam (`अधिकरणानि` filter), or individual Mantra/Sutra/Shloka.
- **Quick-Jump Arrows (`↓`)**: One-tap downward arrows beside Adhikaranas, Sutras/Mantras, and Sections in the compact breadcrumb bar.
- **Full-Text Search & Highlighting**: Search across all 13 books (`ग्रन्थान्वेषणम्`) or within the current book with highlighted matches and contextual snippets.
- **Reading Comfort**: Sepia (`पत्रम्`) with a **Warmth/Dimming slider**, Light (`शुक्लम्`), and Dark (`रात्रिः`) themes, plus Font Size (`14–28 sp`) and Line Spacing (`1.30x–2.00x`) sliders.
- **Study Tools**: Bookmarks with exact verse jump, per-card commentary collapse/expand, and one-tap Copy with automatic citation.

## How to Get the APK (GitHub Releases — Recommended)

Every push to `main` automatically builds a signed release APK (`PrasthanaTrayi-Offline-v1.0.<build>.apk`) via GitHub Actions and publishes it to **Releases**:

1. Open the **Releases** tab on the right side of this GitHub repository (or `/releases`).
2. Pick the latest release (e.g. `v1.0.12`) to view the auto-generated **Changelog**.
3. Download **`PrasthanaTrayi-Offline-v1.0.<build>.apk`** directly onto your Android phone and install it.

*(Alternatively, the APK is also uploaded under **Actions → latest run → Artifacts** with 7-day retention.)*
