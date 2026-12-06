# अद्वैतग्रन्थाः (Advaita GranthaaH)

100% offline desktop study and reading application for **Advaita Vedanta** (`प्रस्थानत्रयी`, `प्रकरणग्रन्थाः`, `स्तोत्राणि`, and `शिष्यग्रन्थाः`) — **39 Sanskrit texts** and their classical commentaries, built natively for **macOS** (SwiftUI + CoreText) and **Windows** (WPF + .NET 8) backed by a shared **SQLite FTS5** corpus.

---

## Platforms & Architecture

### macOS (`macos-swift/`)
- **Apple Native Single-Process App**: Built with Swift, SwiftUI, AppKit, and system `libsqlite3`.
- **Devanagari Typography**: Uses Apple CoreText with **Kohinoor Devanagari** for traditional Sanskrit conjunct shaping (`ब्रह्मसूत्राणि`, `द्वितीयोऽध्यायः`, `शङ्कर`, `त्त्व`, `ङ्ख`).
- **Low Memory Footprint**: Native `LazyVStack` + `ScrollViewReader` with Pada-scoped rendering and automatic long-prose chunking.
- **Shortcuts**: `⌘F` (Search), `⌘N` (New Window), `⌘1` / `⌘2` / `⌘3` (Sepia / Light / Dark), `⌘+` / `⌘-` (Font Size).

### Windows (`windows-native/`)
- **Windows Native WPF App (.NET 8)**: Clean solution split into `AdvaitaGranthaaH.Core`, `AdvaitaGranthaaH.Wpf`, and `AdvaitaGranthaaH.Tests` using `Microsoft.Data.Sqlite`.
- **Installer & Portable Mode (`installer.iss`)**: Single-file Inno Setup installer (`Advaita.GranthaaH_<version>_win-x64-setup.exe`) offering:
  - **Standard Install (Program Files)**: Creates Start Menu/Desktop shortcuts and stores user data in `%LocalAppData%\AdvaitaGranthaaH\user_data.sqlite`.
  - **Portable Mode**: Self-contained folder with `portable.marker`, keeping `user_data.sqlite` alongside `AdvaitaGranthaaH.exe`.
- **Shortcuts**: `Ctrl+F` (Search), `Ctrl+N` (New Window), `Ctrl+1` / `Ctrl+2` / `Ctrl+3` (Sepia / Light / Dark), `Ctrl+` / `Ctrl-` (Font Size).

---

## Study Features (macOS & Windows)

- **100% Sanskrit UI**: Exact Sanskrit division units across all 39 granthas (`विभागः`, `खण्डः`, `प्रश्नः`, `मुण्डकम्`, `प्रकरणम्`, `वल्ली`, `अध्यायः`, `परिच्छेदः`, `सूत्रम्`, `स्तोत्रम्`).
- **3-Pane Reader + `पार्श्वे` (Side-by-Side)**: Simultaneous Moola, Bhashya, and selectable Teeka views (`रत्नप्रभा`, `न्यायनिर्णयः`, `भामतीव्याख्या`, `पञ्चपादिका`, `आनन्दगिरिटीका`, `बृहदारण्यकवार्तिकम्`, `वनमालाव्याख्या`, `तैत्तिरीयवार्तिकम्`, etc.).
- **Hierarchical Navigation**: Chapter pills, Pada pills (`प्रथमः पादः` .. `चतुर्थः पादः`), Adhikarana badges, and `↑` / `↓` jump arrows at every level.
- **Instant SQLite FTS5 Search**: Devanagari matra-aware full-text search across all 39 texts with highlighted snippets and whole-corpus or current-book filtering.
- **Themes & Typography (`अआ`)**: System-matched `स्वतः` default, `पत्रम्` (Sepia with Warmth slider), `शुक्लम्` (Light), and `रात्रिः` (Dark), plus font size and line spacing controls.
- **Multi-Window, Copy with Citation, Bookmarks (`चिह्नितानि`), & 6-Step Sanskrit Welcome Tour (`स्वागत-परिचयः`)**.

---

## Building Locally

### macOS
```bash
bash scripts/package_macos.sh --install
# Or universal .app + .dmg:
bash scripts/package_macos.sh --universal --dmg
```

### Windows
```powershell
dotnet test windows-native/AdvaitaGranthaaH.Tests/AdvaitaGranthaaH.Tests.csproj -c Release
dotnet publish windows-native/AdvaitaGranthaaH.Wpf/AdvaitaGranthaaH.Wpf.csproj `
  -c Release -r win-x64 --self-contained true `
  -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -o dist/win-x64
```

---

## Corpus Pipeline & Local Releases

- `scripts/fetch_advaita_sharada.py` — Fetches all 39 texts + commentaries into `corpus_json/`.
- `scripts/build_corpus_db.py` — Indexes the corpus into `resources/corpus.sqlite` (SQLite FTS5 with Devanagari `tokenchars`).
- `scripts/package_macos.sh` — Builds, codesigns, installs to `/Applications`, and packages a `.dmg` (with an `Applications` drag-and-drop shortcut).
- `scripts/release_macos.sh` — Builds/installs macOS locally, tags `v<VERSION>`, and creates or uploads the `.dmg` to the GitHub Release via `gh`.
- `scripts/release_windows.ps1` — Runs Windows tests, publishes single-file WPF, builds `win-x64-setup.exe` via Inno Setup, and creates or uploads it to the GitHub Release via `gh`.
