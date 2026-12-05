# अद्वैतग्रन्थाः (Advaita GranthaaH)

100% offline desktop study & reading application for **Advaita Vedanta** (Prasthana Trayi, Prakarana Granthas, Stotras, and Disciple Works) — **39 texts** and their Sanskrit commentaries, built natively for macOS in **Swift + SwiftUI + CoreText + SQLite FTS5**.

## Architecture & Highlights

- **Apple Native Single-Process App (`macos-swift/`)**:
  - Uses Apple CoreText with **Kohinoor Devanagari** for traditional Sanskrit conjunct shaping (`ब्रह्मसूत्राणि`, `द्वितीयोऽध्यायः`, `शङ्कर`, `त्त्व`, `ङ्ख`).
  - Ultra-low memory footprint (`~37 MB`) and smooth native `LazyVStack` + `ScrollViewReader` scrolling.
  - 100% Sanskrit UI with exact Sanskrit division units across all 39 granthas (`विभागः`, `खण्डः`, `प्रश्नः`, `मुण्डकम्`, `प्रकरणम्`, `वल्ली`, `अध्यायः`, `परिच्छेदः`, `सूत्रम्`, `स्तोत्रम्`).
- **Study Features**:
  - **3-Pane Reader + `पार्श्वे` (Side-by-Side)** split commentary view (`रत्नप्रभा`, `न्यायनिर्णयः`, `भामतीव्याख्या`, `पञ्चपादिका`, `आनन्दगिरिटीका`, `बृहदारण्यकवार्तिकम्`, `वनमालाव्याख्या`, `तैत्तिरीयवार्तिकम्`, etc.).
  - **Hierarchical Navigation**: Chapter pills, Pada pills (`प्रथमः पादः` .. `चतुर्थः पादः`), Adhikarana badges, and instant `↑` / `↓` jump arrows at every level.
  - **Instant SQLite FTS5 Search (`⌘F`)**: Devanagari matra-aware full-text search across all 39 texts with highlighted snippets.
  - **Themes & Typography (`अआ`)**: System-matched `स्वतः` default, `पत्रम्` (Sepia with Warmth slider), `शुक्लम्` (Light), and `रात्रिः` (Dark), plus font size (`⌘+`/`⌘-`) and line spacing controls.
  - **Multi-Window (`⌘N`)**, **Copy with Citation**, **Bookmarks (`चिह्नितानि`)**, and **First-Launch 6-Step Sanskrit Spotlight Welcome Tour (`स्वागत-परिचयः`)**.

## Building Locally (macOS)

```bash
cd macos-swift
swift build -c release
```

## Corpus Pipeline (`scripts/`)

- `scripts/fetch_advaita_sharada.py` — Fetches all 39 texts + commentaries into `corpus_json/`.
- `scripts/build_corpus_db.py` — Indexes the corpus into `resources/corpus.sqlite` (SQLite FTS5 with Devanagari `tokenchars`).
