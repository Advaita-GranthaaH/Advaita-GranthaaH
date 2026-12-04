# अद्वैतग्रन्थावलिः / प्रस्थानत्रयी (Prasthana Trayi) — Offline Android Reader

Offline Android reader (`com.prasthanatrayi.reader`) for the **Prasthana Trayi** and the complete **Advaita Granthavali** (Upanishads, Brahma Sutras, Bhagavad Gita, Prakarana Granthas, Stotras, and Commentaries), sourced at build time from [Advaita Sharada (Sringeri)](https://advaitasharada.sringeri.net/).

## UI Preview

<p align="center">
  <img src="docs/app-preview.png" alt="Advaita Granthavali Hamburger Drawer UI Preview" width="320" />
</p>

> Interactive HTML mockup: [docs/roadmap-mockup.html](docs/roadmap-mockup.html)

## Features

- **100% Offline**: Zero network permissions; all texts and commentaries are bundled inside the APK.
- **Complete Advaita Library (4 Collections)**:
  - **प्रस्थानत्रयी**: 10 Principal Upanishads (with Kena Pada & Vakya), 4-chapter Brahma Sutras, and Srimad Bhagavad Gita.
  - **प्रकरणग्रन्थाः**: *Vivekachudamani* (with Jagadguru Chandrashekhara Bharati Vyakhya), *Aparokshanubhuti*, *Shatashloki*, *Sarva Vedanta Siddhanta Sara Sangraha*, *Hastamalakiya Bhashya*, *Vedantasara*, *Vedanta Paribhasha*, *Advaita Siddhi*, *Siddhantalesha Sangraha* (with *Krishnalankara*), *Vivaranaprameya Sangraha*, and *Nyayarakshamani*.
  - **स्तोत्राणि**: *Sri Dakshinamurti Stotram* and all 12 *Pancharatna / Panchakam* Stotras.
  - **शिष्यग्रन्थाः**: *Hastamalakiyam* and *Shrutisara Samuddharanam*.
- **Switchable Multi-Commentary Support**:
  - **Brahma Sutras**: *Ratnaprabha* (default), *Nyayanirnaya (Anandagiri)*, *Bhamati*, and *Panchapadika*.
  - **Brihadaranyaka**: *Anandagiri Teeka* + *Brihadaranyaka Vartika*.
  - **Taittiriya**: *Anandagiri Teeka* + *Vanamala* + *Taittiriya Vartika*.
- **Hamburger Side Drawer (`☰`)**: Full-height navigation drawer on both the Home library and Reader (`Chapter → Pada/Brahmana/Valli/Khanda/Anuvaka → Adhikaranam → Sutra/Mantra`).
- **Quick-Jump Arrows (`↓`)**: One-tap downward arrows beside Adhikaranas, Sutras/Mantras, and Sections.
- **Full-Text Search & Highlighting**: Search across all bundled texts (`ग्रन्थान्वेषणम्`) or within any book with highlighted matches and contextual snippets.
- **Reading Comfort**: Sepia (`पत्रम्`) with a **Warmth/Dimming slider**, Light (`शुक्लम्`), and Dark (`रात्रिः`) themes, Font Size (`14–28 sp`), Line Spacing (`1.30x–2.00x`), Bookmarks with exact verse jump, and one-tap Copy with citation.

## How to Get the APK (GitHub Releases — Recommended)

Every push to `main` automatically builds a signed release APK (`PrasthanaTrayi-Offline-v1.0.<build>.apk`) via GitHub Actions and publishes it to **Releases**:

1. Open the **Releases** tab on the right side of this GitHub repository (or `/releases`).
2. Pick the latest release to view the auto-generated **Changelog**.
3. Download **`PrasthanaTrayi-Offline-v1.0.<build>.apk`** directly onto your Android phone and install it.

*(Alternatively, the APK is also uploaded under **Actions → latest run → Artifacts** with 7-day retention.)*
