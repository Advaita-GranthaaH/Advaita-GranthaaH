# Advaita GranthaaH Android (अद्वैतग्रन्थावलिः)

Offline, 100% Sanskrit-UI Android reader (`com.advaitagranthaah.reader`) for the **Advaita Granthavali** (Prasthana Trayi, Prakarana Granthas, Stotras, Disciple Works, and Commentaries), sourced at build time from [Advaita Sharada (Sringeri)](https://advaitasharada.sringeri.net/).

## UI Preview

<p align="center">
  <img src="docs/app-preview.png" alt="Advaita Granthavali Hamburger Drawer UI Preview" width="320" />
</p>

> Interactive HTML mockup: [docs/roadmap-mockup.html](docs/roadmap-mockup.html)

## Features

- **100% Sanskrit In-App UI**: Every navigation label, filter, search bar, setting, and action inside the app is in pure Devanagari Sanskrit.
- **100% Offline & Zero Permissions**: The app **does not require or request any Android permissions** (no Internet, no Storage, no Location, no Notifications, no Camera, no background services). All texts and commentaries are bundled inside the APK, and all preferences/bookmarks stay strictly on your device.
- **First-Launch Welcome Tour (`स्वागत-परिचयः`)**: Interactive spotlight walkthrough on first launch, replayable anytime from the hamburger drawer (`☰`).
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
- **App-Wide Themes & Comfort**: Follows your **System theme (`स्वतः`)** by default (Dark or Light), with manual **Light (`शुक्लम्`)**, **Sepia (`पत्रम्` + Warmth/Dimming slider)**, and **Dark (`रात्रिः`)** modes across both the library index and reader, plus Font Size (`14–28`), Line Spacing (`1.30–2.00`), in-screen Bookmarks (`चिह्नितानि`) with exact verse jump, and one-tap Copy with citation.
- **Responsive Tablet & Phone UI**: Phones (`< 600dp`) use Hamburger drawers and single-column cards; tablets (`>= 600dp`) get a permanent library sidebar, adaptive multi-column grid, docked TOC, and `पार्श्वे` side-by-side Moola + Bhashya/Vyakhya reading.

## Permissions & Privacy

**Advaita GranthaaH requires zero Android permissions.**

- `AndroidManifest.xml` declares **no `<uses-permission>` entries** at all.
- No network access (`INTERNET`), no file/storage access, no telemetry, no analytics, and no ads.
- Everything runs 100% locally offline using bundled assets and private app storage for your bookmarks and reading preferences.

## How to Get the APK (GitHub Releases — Recommended)

Every push to `main` automatically builds a signed release APK (`AdvaitaGranthaaH-Offline-v1.0.<build>.apk`) via GitHub Actions and publishes it to **Releases**:

1. Open the **Releases** tab on the right side of this GitHub repository (or `/releases`).
2. Pick the latest release to view the auto-generated **Changelog**.
3. Download **`AdvaitaGranthaaH-Offline-v1.0.<build>.apk`** directly onto your Android phone and install it.

> **Updating from `v1.0.25` or earlier**: Releases up to `v1.0.25` were signed with per-build ephemeral keys. Please uninstall `v1.0.25` (or older) once before installing `v1.0.26`. From **`v1.0.26` onward**, all releases share a persistent signing key so future updates install directly in place without uninstalling.

*(Alternatively, the APK is also uploaded under **Actions → latest run → Artifacts** with 7-day retention.)*
