import SwiftUI
import AppKit

private let websiteURL = URL(string: "https://advaita-granthaah.github.io/")!
private let githubURL = URL(string: "https://github.com/GranthaSangraha/Advaita-GranthaaH")!

private let collectionIDs: [String] = ["prasthana", "prakarana", "stotra", "shishya"]

/// Coordinate space of the reader's scrolling viewport (origin = top-left of
/// the visible area, so a card frame's minY turns negative as the user scrolls).
private let readerScrollSpace = "readerScrollViewport"

/// Reports each rendered `EntryCardView`'s frame in the reader viewport so the
/// reader can follow the scroll position (and the sidebar can follow it too).
private struct ReaderEntryFramesKey: PreferenceKey {
    static var defaultValue: [Int: CGRect] = [:]
    static func reduce(value: inout [Int: CGRect], nextValue: () -> [Int: CGRect]) {
        value.merge(nextValue(), uniquingKeysWith: { $1 })
    }
}

private func tourSteps() -> [(title: String, desc: String)] {
    [
        (
            t("चत्वारः ग्रन्थवर्गाः", "Four collections"),
            t("वामपार्श्वे प्रस्थानत्रयी, प्रकरणग्रन्थाः, स्तोत्राणि, शिष्यग्रन्थाः च इति चत्वारः वर्गाः सन्ति ।",
              "The left sidebar holds the four collections: Prasthanatrayi, Prakarana Granthas, Stotras and Disciple Works.")
        ),
        (
            t("समग्रग्रन्थान्वेषणम्", "Search every text"),
            t("उपरि 'अन्वेषणम्' द्वारा ४० ग्रन्थेषु भाष्य-टीकासहितं द्रुतम् अन्वेषणं कर्तुं शक्यते ।",
              "Use Search at the top to search all 40 texts, including bhashya and teeka, instantly.")
        ),
        (
            t("वर्णः अक्षरविन्यासश्च", "Appearance and text"),
            t("‘अआ’ नुत्वा स्वतः, पत्रम्, शुक्लम्, रात्रिः इति वर्णं तथा अक्षरप्रमाणं परिवर्तयतु ।",
              "Open Aa to switch between System, Sepia, Light and Dark, and to change text size and line spacing.")
        ),
        (
            t("ग्रन्थचयनम्", "Choose a text"),
            t("कस्यचित् ग्रन्थस्य उपरि स्पृष्ट्वा पठनं प्रारभताम् । प्रत्येकस्य ग्रन्थस्य स्वकीयः विभागः दृश्यते ।",
              "Click any text to start reading. Each text keeps its own sections.")
        ),
        (
            t("पार्श्वे अध्ययनम्", "Read side by side"),
            t("पठन् ‘पार्श्वे’ इति विकल्पात् श्रीशाङ्करभाष्यं टीकां च पार्श्वयोः युगपत् पठितुं शक्यते ।",
              "While reading, turn on Side by side to read Shankara’s bhashya and the teeka together.")
        ),
        (
            t("चिह्नितानि अनुवर्तनं च", "Bookmarks and resume"),
            t("पठिताः श्लोकाः चिह्नयितुं शक्यन्ते, ‘अनुवर्तताम्’ द्वारा पूर्वपठितस्थलं प्रति गन्तुं शक्यते ।",
              "Bookmark verses as you read, and use Continue to return to where you left off.")
        ),
    ]
}

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.colorScheme) var systemScheme

    var pal: AppPalette {
        AppPalette.resolve(mode: model.prefs.themeMode, warmth: model.prefs.sepiaWarmth, systemScheme: systemScheme)
    }

    var body: some View {
        let lang = model.prefs.lang
        ZStack(alignment: .topTrailing) {
            pal.bg.ignoresSafeArea()

            if model.activeBook != nil {
                ReaderView(pal: pal, lang: lang)
                    .allowsHitTesting(model.tourStep == nil)
            } else {
                LibraryView(pal: pal, lang: lang)
                    .allowsHitTesting(model.tourStep == nil)
            }

            if model.showAaPanel {
                Button(action: { model.showAaPanel = false }) {
                    Color.black.opacity(0.001)
                        .ignoresSafeArea()
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                AaPopover(pal: pal, lang: lang)
                    .padding(.top, 54)
                    .padding(.trailing, 16)
                    .transition(.opacity)
            }

            if let step = model.tourStep {
                TourOverlay(pal: pal, step: step, lang: lang)
            }

            if !model.toastMsg.isEmpty {
                VStack {
                    Spacer()
                    HStack {
                        Spacer()
                        Text(model.toastMsg)
                            .font(devaFont(13, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(pal.accent)
                            .cornerRadius(10)
                            .padding(18)
                    }
                }
            }
        }
        .foregroundColor(pal.text)
        .focusEffectDisabled()
        .onExitCommand {
            if model.showAaPanel { model.showAaPanel = false }
        }
        .sheet(isPresented: $model.showSearchSheet) {
            SearchSheetView(pal: pal, lang: model.prefs.lang)
                .environmentObject(model)
        }
    }
}

struct LibraryView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.openWindow) var openWindow
    let pal: AppPalette
    let lang: UILanguage

    var filteredBooks: [BookSummary] {
        let q = model.libraryFilter.trimmingCharacters(in: .whitespacesAndNewlines)
        return model.catalog.filter { b in
            if !q.isEmpty {
                return b.titleSa.contains(q)
            }
            return b.collection == model.activeCollection
        }
    }

    var mixedAuthors: Bool {
        let authors = Set(model.catalog.filter { $0.collection == model.activeCollection }.map(\.authorSa))
        return authors.count > 1
    }

    var footerNote: String {
        let tagline = t("पूर्णतया अन्तर्जालरहितम्", "Fully offline")
        let version = (Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String) ?? ""
        return version.isEmpty ? tagline : "\(tagline) · \(version)"
    }

    var body: some View {
        VStack(spacing: 0) {
            // Topbar
            HStack(spacing: 10) {
                Text(t("अद्वैतग्रन्थाः", "Advaita GranthaaH"))
                    .font(uiFont(20, weight: .bold))
                    .foregroundColor(pal.accent)
                Spacer()
                if let rs = model.readingState {
                    Button {
                        model.openBook(rs.bookId, chapter: rs.chapterNumber, entryIndex: rs.entryIndex)
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "play.fill")
                                .font(.system(size: 10, weight: .bold))
                            Text(t("अनुवर्तताम्", "Continue"))
                                .font(uiFont(13, weight: .semibold))
                        }
                    }
                    .buttonStyle(PillButtonStyle(active: model.tourStep == 5, pal: pal))
                }
                Button {
                    model.showSearchSheet = true
                    model.showAaPanel = false
                } label: {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 13, weight: .semibold))
                }
                .help(t("अन्वेषणम् (⌘F)", "Search (⌘F)"))
                .buttonStyle(PillButtonStyle(active: model.tourStep == 1, pal: pal))

                Button {
                    openWindow(id: "main")
                } label: {
                    Image(systemName: "plus.square.on.square")
                        .font(.system(size: 13, weight: .semibold))
                }
                .help(t("नूतनसन्दर्भगवाक्षः (⌘N)", "New window (⌘N)"))
                .buttonStyle(PillButtonStyle(active: false, pal: pal))

                Button {
                    model.showAaPanel.toggle()
                } label: {
                    Text(t("अआ", "Aa"))
                        .font(uiFont(13, weight: .bold))
                }
                .help(t("प्रदर्शनम्", "Display"))
                .buttonStyle(PillButtonStyle(active: model.tourStep == 2, pal: pal))
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(pal.card)
            .overlay(Rectangle().frame(height: 1).foregroundColor(pal.border), alignment: .bottom)

            HStack(spacing: 0) {
                // Left Sidebar
                VStack(spacing: 6) {
                    VStack(spacing: 6) {
                        ForEach(collectionIDs, id: \.self) { col in
                            let count = model.catalog.filter { $0.collection == col }.count
                            let isActive = !model.showBookmarks && model.activeCollection == col
                            Button {
                                model.showBookmarks = false
                                model.activeCollection = col
                            } label: {
                                HStack {
                                    Text(collectionLabel(col))
                                        .font(uiFont(15, weight: .bold))
                                    Spacer()
                                    Text(num(count))
                                        .font(uiFont(13, weight: .semibold))
                                }
                                .padding(.horizontal, 12)
                                .padding(.vertical, 10)
                                .background(isActive ? pal.accentSoft : pal.bg)
                                .foregroundColor(isActive ? pal.accent : pal.text)
                                .cornerRadius(9)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 9)
                                        .stroke(isActive ? pal.accent : pal.border, lineWidth: 1)
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(model.tourStep == 0 ? 4 : 0)
                    .overlay(
                        RoundedRectangle(cornerRadius: 11)
                            .stroke(model.tourStep == 0 ? pal.accent : Color.clear, lineWidth: 2)
                    )

                    Spacer()

                    Text(footerNote)
                        .font(uiFont(10.5))
                        .foregroundColor(pal.muted)
                        .opacity(0.62)
                        .lineLimit(1)
                        .truncationMode(.tail)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.bottom, 7)

                    Rectangle()
                        .frame(height: 1)
                        .foregroundColor(pal.border)

                    HStack(spacing: 6) {
                        SidebarFooterButton(
                            pal: pal,
                            active: model.showBookmarks || model.tourStep == 5,
                            tooltip: t("चिह्नितानि", "Bookmarks"),
                            action: { model.showBookmarks.toggle() }
                        ) {
                            HStack(spacing: 4) {
                                Image(systemName: model.showBookmarks ? "star.fill" : "star")
                                    .font(.system(size: 12, weight: .semibold))
                                Text(num(model.bookmarks.count))
                                    .font(uiFont(11, weight: .semibold))
                            }
                        }

                        SidebarFooterButton(
                            pal: pal,
                            active: false,
                            tooltip: t("स्वागत-परिचयः", "Welcome tour"),
                            action: { model.tourStep = 0 }
                        ) {
                            NamasteIcon().frame(width: 15, height: 15)
                        }

                        SidebarFooterButton(
                            pal: pal,
                            active: false,
                            tooltip: t("अद्यतनानि", "Updates"),
                            action: { openWindow(id: "updates") }
                        ) {
                            Image(systemName: "arrow.triangle.2.circlepath")
                                .font(.system(size: 12, weight: .semibold))
                        }

                        Spacer(minLength: 0)

                        SidebarFooterButton(
                            pal: pal,
                            active: false,
                            tooltip: t("जालस्थानम्", "Website"),
                            action: { NSWorkspace.shared.open(websiteURL) }
                        ) {
                            Image(systemName: "globe")
                                .font(.system(size: 12.5, weight: .medium))
                        }

                        SidebarFooterButton(
                            pal: pal,
                            active: false,
                            tooltip: "GitHub",
                            action: { NSWorkspace.shared.open(githubURL) }
                        ) {
                            GitHubMark().frame(width: 14, height: 14)
                        }
                    }
                }
                .padding(12)
                .frame(width: 244)
                .background(pal.card)
                .overlay(Rectangle().frame(width: 1).foregroundColor(pal.border), alignment: .trailing)

                // Right Main Area
                VStack(spacing: 0) {
                    HStack {
                        let credit = sectionCredit(
                            for: model.activeCollection,
                            books: model.catalog.filter { $0.collection == model.activeCollection },
                            lang: lang
                        )
                        VStack(alignment: .leading, spacing: 2) {
                            Text(model.showBookmarks ? t("चिह्नितानि", "Bookmarks") : collectionLabel(model.activeCollection))
                                .font(uiFont(18, weight: .bold))
                            Text(model.showBookmarks
                                 ? t("चिह्निताः मन्त्राः श्लोकाश्च", "Bookmarked verses")
                                 : credit)
                                .font(uiFont(13))
                                .foregroundColor(pal.muted)
                        }
                        Spacer()
                        if !model.showBookmarks {
                            if model.tourStep != nil {
                                Text(model.libraryFilter.isEmpty ? t("ग्रन्थान्वेषणम्", "Search the library") : model.libraryFilter)
                                    .font(uiFont(14))
                                    .foregroundColor(model.libraryFilter.isEmpty ? pal.muted : pal.text)
                                    .frame(width: 260, alignment: .leading)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(pal.bg)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(pal.border, lineWidth: 1))
                            } else {
                                TextField(t("ग्रन्थान्वेषणम्", "Search the library"), text: $model.libraryFilter)
                                    .textFieldStyle(.plain)
                                    .font(uiFont(14))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .frame(width: 260)
                                    .background(pal.bg)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(pal.border, lineWidth: 1))
                            }
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.vertical, 12)
                    .background(pal.card)
                    .overlay(Rectangle().frame(height: 1).foregroundColor(pal.border), alignment: .bottom)

                    ScrollView {
                        if model.showBookmarks {
                            bookmarksList
                        } else {
                            LazyVGrid(columns: [GridItem(.adaptive(minimum: 270), spacing: 14)], spacing: 14) {
                                ForEach(Array(filteredBooks.enumerated()), id: \.element.id) { idx, book in
                                    BookCard(book: book, pal: pal, lang: lang, showAuthor: mixedAuthors, highlighted: model.tourStep == 3 && idx == 0) {
                                        model.openBook(book.id)
                                    }
                                }
                            }
                            .padding(20)
                        }
                    }
                }
            }
        }
    }

    var bookmarksList: some View {
        VStack(spacing: 10) {
            if model.bookmarks.isEmpty {
                Text(t("चिह्नितानि न सन्ति । पठन् ☆ नुदतु ।", "No bookmarks yet. Tap ☆ while reading."))
                    .font(uiFont(15))
                    .foregroundColor(pal.muted)
                    .padding(.top, 60)
            } else {
                ForEach(model.bookmarks) { bm in
                    Button {
                        model.openBook(bm.bookId, chapter: bm.chapterNumber, entryIndex: bm.entryIndex)
                    } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text("\(bm.bookTitleSa) • \(bm.heading)")
                                    .font(devaFont(14, weight: .bold))
                                    .foregroundColor(pal.accent)
                                Spacer()
                                Text(SanskritFormat.formatDivisionItem(bookId: bm.bookId, collection: bm.collection, number: bm.chapterNumber, english: lang == .en))
                                    .font(uiFont(12))
                                    .foregroundColor(pal.muted)
                            }
                            Text(bm.moolaPreview)
                                .font(devaFont(14))
                                .foregroundColor(pal.text)
                                .lineLimit(2)
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(pal.card)
                        .cornerRadius(12)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.border, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(20)
    }
}

struct BookCard: View {
    let book: BookSummary
    let pal: AppPalette
    let lang: UILanguage
    var showAuthor: Bool = false
    var highlighted: Bool = false
    let action: () -> Void

    /// The author sometimes carries its commentary in parentheses
    /// (e.g. श्रीशङ्करभगवत्पूज्यपादाः (श्रीचन्द्रशेखरभारतीव्याख्या)). Put that note on
    /// its own line so the commentary name is never cut off.
    private func splitAuthor(_ author: String) -> String {
        guard let range = author.range(of: " (") else { return author }
        let head = String(author[..<range.lowerBound])
        let tail = String(author[range.lowerBound...]).trimmingCharacters(in: .whitespaces)
        return head + "\n" + tail
    }

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                Text(book.titleSa)
                    .font(devaFont(18, weight: .bold))
                    .foregroundColor(pal.text)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
                    .truncationMode(.tail)
                if lang == .en {
                    Text(book.titleEn)
                        .font(.system(size: 12))
                        .foregroundColor(pal.muted)
                        .lineLimit(1)
                        .truncationMode(.tail)
                }
                HStack(spacing: 8) {
                    Text(SanskritFormat.formatDivisionCount(
                        bookId: book.id,
                        collection: book.collection,
                        count: book.chapterCount,
                        english: lang == .en
                    ))
                    .font(uiFont(13.5))
                    .foregroundColor(pal.muted)
                    Spacer(minLength: 4)
                    if book.teekaOptions.count > 1 {
                        Text(t("+\(num(book.teekaOptions.count)) व्याख्या", "+\(book.teekaOptions.count) commentaries"))
                            .font(uiFont(11, weight: .bold))
                            .foregroundColor(pal.accent)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(pal.accentSoft)
                            .cornerRadius(999)
                    }
                }
                if showAuthor && !book.authorSa.isEmpty {
                    Text(splitAuthor(book.authorSa))
                        .font(devaFont(12.5))
                        .foregroundColor(pal.muted)
                        .lineLimit(2)
                }
                if !book.teekaOptions.isEmpty {
                    Text(book.teekaOptions.map(\.nameSa).joined(separator: " • "))
                        .font(devaFont(12))
                        .foregroundColor(pal.accent)
                        .lineLimit(2)
                        .truncationMode(.tail)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, minHeight: 180, alignment: .topLeading)
            .background(pal.card)
            .clipShape(RoundedRectangle(cornerRadius: 14))
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(highlighted ? pal.accent : pal.border, lineWidth: highlighted ? 2 : 1)
            )
        }
        .buttonStyle(.plain)
    }
}

/// Mutable scroll-following state for `ReaderView`. Held with `@StateObject`
/// because this toolchain cannot expand the `@State` macro (the rest of the
/// project avoids `@State` for the same reason); plain vars are enough since
/// the view never needs to redraw from these values.
private final class ReaderScrollTracker: ObservableObject {
    var viewportHeight: CGFloat = 0
    var lastTopEntryIndex: Int = -1
    /// Baseline minY captured after a chapter/pada change; used to tell a real
    /// user scroll apart from the initial layout / a programmatic jump.
    var scrollBaselineY: CGFloat?
    var hasScrolledContent = false
    /// Set when an automatic chapter/pada advance fires, cleared when the
    /// content changes, so a single boundary is crossed only once.
    var autoAdvanceLocked = false
    /// Ignore frame reports for a moment after a programmatic scroll (chapter
    /// open, resume, sidebar jump) so it can't look like the user hit an edge.
    var suppressFrames = false
}

struct ReaderView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.openWindow) var openWindow
    let pal: AppPalette
    let lang: UILanguage

    // Scroll-following state.
    @StateObject private var tracker = ReaderScrollTracker()

    var visibleToc: [TocItem] {
        if model.padas.isEmpty || model.activePada.isEmpty {
            return model.toc
        }
        return model.toc.filter { $0.subSection == model.activePada || $0.subSection.isEmpty }
    }

    var visibleEntries: [(pos: Int, entry: EntryRecord)] {
        // Always show the whole chapter. Filtering this list by `activePada`
        // would re-filter the LazyVStack while scrolling (noteVisibleEntry
        // updates activePada), making the content vanish / jump. The sidebar
        // (`visibleToc`) may still filter by pada.
        model.entries.enumerated().map { (pos: $0.offset, entry: $0.element) }
    }

    var bookmarkedIndices: Set<Int> {
        guard let book = model.activeBook else { return [] }
        return Set(
            model.bookmarks
                .filter { $0.bookId == book.id && $0.chapterNumber == model.activeChapterNum }
                .map(\.entryIndex)
        )
    }

    /// Forget scroll tracking when the rendered content changes (chapter or
    /// book), so the new content's first layout is never mistaken for a scroll.
    private func resetScrollTracking() {
        tracker.autoAdvanceLocked = false
        tracker.hasScrolledContent = false
        tracker.lastTopEntryIndex = -1
        tracker.scrollBaselineY = nil
    }

    /// Like `resetScrollTracking`, but also ignores the frames produced by a
    /// programmatic scroll for a short moment.
    private func suppressScrollFollowing() {
        resetScrollTracking()
        tracker.suppressFrames = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
            tracker.suppressFrames = false
        }
    }

    /// Analyse the frames reported by the visible entry cards.
    private func handleEntryFrames(_ frames: [Int: CGRect]) {
        guard !tracker.suppressFrames else {
            tracker.scrollBaselineY = nil
            return
        }
        guard tracker.viewportHeight > 1, !frames.isEmpty else { return }
        let ordered = frames.sorted { $0.value.minY < $1.value.minY }
        guard let first = ordered.first, let last = ordered.last else { return }

        // Capture a baseline for this content; a real scroll moves the top of
        // the content away from it. This ignores the initial layout and any
        // jump caused by a programmatic scroll.
        if tracker.scrollBaselineY == nil {
            tracker.scrollBaselineY = first.value.minY
        } else if let baseline = tracker.scrollBaselineY,
                  abs(first.value.minY - baseline) > 12 {
            tracker.hasScrolledContent = true
        }

        // Highlight the entry at the top edge of the viewport (throttled to
        // changes only, and never re-entrantly from within the same frame).
        let top = ordered.first(where: { $0.value.maxY > 1 }) ?? first
        if top.key != tracker.lastTopEntryIndex {
            tracker.lastTopEntryIndex = top.key
            if top.key != model.activeEntryIndex {
                DispatchQueue.main.async { model.noteVisibleEntry(top.key) }
            }
        }

        guard tracker.hasScrolledContent, !tracker.autoAdvanceLocked else { return }

        // Content end: only after the user deliberately pulls past the natural
        // bottom (the last card ~56 pt above the viewport edge), so the final
        // mantra can still be scrolled to and read. The whole chapter is
        // rendered, so crossing the end means the next chapter.
        if last.value.maxY <= tracker.viewportHeight - 56, first.value.minY < -2 {
            tracker.autoAdvanceLocked = true
            if let next = model.nextChapterNumber(), model.hasNextChapter() {
                DispatchQueue.main.async {
                    model.loadChapter(next, entryIndex: 0)
                }
            }
        } else if first.value.minY > 20, top.key == first.key, canRetreat {
            // Pulled past the top of the content (rubber-band overscroll).
            tracker.autoAdvanceLocked = true
            DispatchQueue.main.async {
                model.jumpToPrevEntry(fromIndex: 0)
            }
        }
    }

    /// Is there a chapter before the current position that the top edge can
    /// scroll back to?
    private var canRetreat: Bool {
        model.hasPrevChapter()
    }

    var body: some View {
        if let book = model.activeBook {
            readerBody(book: book)
        }
    }

    @ViewBuilder
    private func readerBody(book: BookSummary) -> some View {
        let chapTitle = model.chapters.first(where: { $0.number == model.activeChapterNum })?.titleSa ?? ""

        VStack(spacing: 0) {
            // Reader Topbar
            HStack(spacing: 8) {
                Button { model.closeBookToLibrary() } label: {
                    Text(t("← ग्रन्थालयः", "← Library")).font(uiFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))
                .help(t("ग्रन्थालयः", "Library"))

                Button { model.showToc.toggle() } label: {
                    Text(t("☰ सूची", "☰ Contents"))
                        .font(uiFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: model.showToc, pal: pal))
                .help(t("विषयसूची", "Contents"))

                VStack(alignment: .leading, spacing: 1) {
                    Text(book.titleSa).font(devaFont(15, weight: .bold)).lineLimit(1)
                    Text(chapTitle).font(uiFont(12)).foregroundColor(pal.accent).lineLimit(1)
                }

                Spacer()

                viewGroup(book: book)
                    .help(t("दर्शनीयांशं चिनुत", "Choose what to show"))

                Button { model.showSearchSheet = true; model.showAaPanel = false } label: {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))
                .help(t("अन्वेषणम् (⌘F)", "Search (⌘F)"))

                Button { openWindow(id: "main") } label: {
                    Image(systemName: "plus.square.on.square")
                        .font(.system(size: 13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))
                .help(t("नूतनसन्दर्भगवाक्षः (⌘N)", "New window (⌘N)"))

                Button { model.showAaPanel.toggle() } label: {
                    Text(t("अआ", "Aa")).font(uiFont(13, weight: .bold))
                }
                .buttonStyle(PillButtonStyle(active: true, pal: pal))
                .help(t("प्रदर्शनम्", "Display"))
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 9)
            .background(pal.card)
            .overlay(Rectangle().frame(height: 1).foregroundColor(pal.border), alignment: .bottom)

            HStack(spacing: 0) {
                // Left TOC Pane with Chapter + Pada + Adhikarana + Sutra/Mantra
                if model.showToc {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(t("विषयसूची", "Contents"))
                            .font(uiFont(13, weight: .bold))
                            .foregroundColor(pal.accent)

                        // Chapter Pills
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(model.chapters) { ch in
                                    let active = ch.number == model.activeChapterNum
                                    Button {
                                        model.loadChapter(ch.number)
                                    } label: {
                                        Text(num(ch.number))
                                            .font(uiFont(13, weight: .bold))
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 4)
                                            .background(active ? pal.accentSoft : pal.bg)
                                            .foregroundColor(active ? pal.accent : pal.muted)
                                            .cornerRadius(6)
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 6)
                                                    .stroke(active ? pal.accent : pal.border, lineWidth: 1)
                                            )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        // Pada / Sub-section Pills (e.g. Brahma Sutras)
                        if model.padas.count > 1 {
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 6) {
                                    ForEach(model.padas, id: \.self) { pada in
                                        let active = pada == model.activePada
                                        Button {
                                            model.selectPada(pada)
                                        } label: {
                                            Text(pada)
                                                .font(devaFont(11.5, weight: .semibold))
                                                .padding(.horizontal, 9)
                                                .padding(.vertical, 4)
                                                .background(active ? pal.accentFill : pal.bg)
                                                .foregroundColor(active ? .white : pal.text)
                                                .cornerRadius(999)
                                                .overlay(
                                                    RoundedRectangle(cornerRadius: 999)
                                                        .stroke(active ? pal.accent : pal.border, lineWidth: 1)
                                                )
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                            }
                        }

                        Divider().background(pal.border)

                        // Adhikarana + Sutra/Mantra List
                        ScrollView {
                            LazyVStack(spacing: 6) {
                                ForEach(visibleToc) { item in
                                    let active = item.entryIndex == model.activeEntryIndex
                                    Button {
                                        model.selectEntry(item.entryIndex)
                                    } label: {
                                        VStack(alignment: .leading, spacing: 2) {
                                            if !item.adhikarana.isEmpty {
                                                Text(item.adhikarana)
                                                    .font(devaFont(11.5, weight: .bold))
                                                    .foregroundColor(pal.accent)
                                            }
                                            Text(item.heading.isEmpty ? item.entryId : item.heading)
                                                .font(devaFont(13.5, weight: .semibold))
                                                .foregroundColor(pal.text)
                                            if !item.moolaPreview.isEmpty {
                                                Text(item.moolaPreview)
                                                    .font(devaFont(12))
                                                    .foregroundColor(pal.muted)
                                                    .lineLimit(1)
                                            }
                                        }
                                        .padding(9)
                                        .frame(maxWidth: .infinity, alignment: .leading)
                                        .background(active ? pal.accentSoft : pal.bg)
                                        .cornerRadius(8)
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 8)
                                                .stroke(active ? pal.accent : pal.border, lineWidth: 1)
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                    .padding(10)
                    .frame(width: 280)
                    .background(pal.card)
                    .overlay(Rectangle().frame(width: 1).foregroundColor(pal.border), alignment: .trailing)
                }

                // Right Reader Workspace
                VStack(spacing: 0) {
                    if !book.teekaOptions.isEmpty && model.showTeeka {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                Text(t("व्याख्याः :", "Commentaries:"))
                                    .font(uiFont(12, weight: .semibold))
                                    .foregroundColor(pal.muted)
                                ForEach(book.teekaOptions) { opt in
                                    let active = opt.id == model.activeTeekaId
                                    Button {
                                        model.activeTeekaId = opt.id
                                    } label: {
                                        Text((active ? "✓ " : "") + opt.nameSa)
                                            .font(devaFont(12.5, weight: .semibold))
                                            .padding(.horizontal, 12)
                                            .padding(.vertical, 5)
                                            .background(active ? pal.accentFill : pal.bg)
                                            .foregroundColor(active ? .white : pal.text)
                                            .cornerRadius(999)
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 999)
                                                    .stroke(active ? pal.accent : pal.border, lineWidth: 1)
                                            )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal, 18)
                            .padding(.vertical, 8)
                        }
                        .background(pal.card)
                        .overlay(Rectangle().frame(height: 1).foregroundColor(pal.border), alignment: .bottom)
                    }

                    if model.padas.count > 1 || (!model.activePada.isEmpty && (model.hasPrevSection() || model.hasNextSection())) {
                        HStack(spacing: 8) {
                            if !model.activePada.isEmpty {
                                Text(model.activePada)
                                    .font(devaFont(12.5, weight: .bold))
                                    .foregroundColor(pal.accent)
                            }
                            Spacer()
                            if model.hasPrevSection() {
                                Button {
                                    model.jumpToPrevSection()
                                } label: {
                                    Text(book.id == "brahmasutra"
                                         ? t("↑ पूर्वः पादः", "↑ Previous pada")
                                         : t("↑ पूर्वः विभागः", "↑ Previous section"))
                                        .font(uiFont(12, weight: .bold))
                                }
                                .buttonStyle(PillButtonStyle(active: false, pal: pal))
                            }
                            if model.hasNextSection() {
                                Button {
                                    model.jumpToNextSection()
                                } label: {
                                    Text(book.id == "brahmasutra"
                                         ? t("अग्रिमः पादः ↓", "Next pada ↓")
                                         : t("अग्रिमः विभागः ↓", "Next section ↓"))
                                        .font(uiFont(12, weight: .bold))
                                }
                                .buttonStyle(PillButtonStyle(active: true, pal: pal))
                            }
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 6)
                        .background(pal.card)
                        .overlay(Rectangle().frame(height: 1).foregroundColor(pal.border), alignment: .bottom)
                    }

                    ScrollViewReader { proxy in
                        let currentBookmarks = bookmarkedIndices
                        ScrollView {
                            LazyVStack(spacing: 16) {
                                ForEach(visibleEntries, id: \.entry.id) { item in
                                    let entry = item.entry
                                    let entryPos = item.pos
                                    EntryCardView(
                                        entry: entry,
                                        book: book,
                                        pal: pal,
                                        lang: lang,
                                        isActive: entry.entryIndex == model.activeEntryIndex,
                                        isBookmarked: currentBookmarks.contains(entry.entryIndex),
                                        showMoola: model.showMoola,
                                        showBhashya: model.showBhashya,
                                        showTeeka: model.showTeeka,
                                        sideBySide: model.sideBySide,
                                        activeTeekaId: model.activeTeekaId,
                                        fontSize: model.prefs.fontSize,
                                        lineSpacing: model.prefs.lineSpacing,
                                        hasPrevAdh: model.hasPrevAdhikarana(fromIndex: entryPos),
                                        hasNextAdh: model.hasNextAdhikarana(fromIndex: entryPos),
                                        hasPrevEntry: model.hasPrevEntry(fromIndex: entryPos),
                                        hasNextEntry: model.hasNextEntry(fromIndex: entryPos),
                                        onPrevAdh: { model.jumpToPrevAdhikarana(fromIndex: entryPos) },
                                        onNextAdh: { model.jumpToNextAdhikarana(fromIndex: entryPos) },
                                        onPrevEntry: { model.jumpToPrevEntry(fromIndex: entryPos) },
                                        onNextEntry: { model.jumpToNextEntry(fromIndex: entryPos) },
                                        onCopy: { model.copyWithCitation(entry) },
                                        onToggleBookmark: { model.toggleBookmark(for: entry) }
                                    )
                                    .background(
                                        GeometryReader { geo in
                                            Color.clear.preference(
                                                key: ReaderEntryFramesKey.self,
                                                value: [entry.entryIndex: geo.frame(in: .named(readerScrollSpace))]
                                            )
                                        }
                                    )
                                    .id(entry.entryIndex)
                                }

                                // Bottom Prev / Next Bar (steps through padas/sections first, then chapters)
                                HStack {
                                    if model.hasPrevSection() {
                                        Button { model.jumpToPrevSection() } label: {
                                            Text(model.padas.count > 1
                                                 ? (book.id == "brahmasutra" ? t("← पूर्वः पादः", "← Previous pada") : t("← पूर्वः विभागः", "← Previous section"))
                                                 : t("← पूर्वः", "← Previous"))
                                                .font(uiFont(13, weight: .bold))
                                        }
                                        .buttonStyle(PillButtonStyle(active: false, pal: pal))
                                    }
                                    Spacer()
                                    if model.hasNextSection() {
                                        Button { model.jumpToNextSection() } label: {
                                            Text(model.padas.count > 1
                                                 ? (book.id == "brahmasutra" ? t("अग्रिमः पादः →", "Next pada →") : t("अग्रिमः विभागः →", "Next section →"))
                                                 : t("अग्रिमः →", "Next →"))
                                                .font(uiFont(13, weight: .bold))
                                        }
                                        .buttonStyle(PillButtonStyle(active: true, pal: pal, solid: true))
                                    }
                                }
                                .padding(.top, 8)
                            }
                            .padding(20)
                            .frame(maxWidth: .infinity)
                        }
                        .coordinateSpace(name: readerScrollSpace)
                        .background(
                            GeometryReader { geo in
                                Color.clear
                                    .onAppear { tracker.viewportHeight = geo.size.height }
                                    .onChange(of: geo.size.height) { h in
                                        tracker.viewportHeight = h
                                        // A resize can make the content end visible
                                        // without scrolling; don't treat it as one.
                                        resetScrollTracking()
                                    }
                            }
                        )
                        .onPreferenceChange(ReaderEntryFramesKey.self) { frames in
                            handleEntryFrames(frames)
                        }
                        .onChange(of: model.scrollTargetIndex) { target in
                            if let target {
                                suppressScrollFollowing()
                                proxy.scrollTo(target, anchor: .top)
                                if model.pendingScrollEntryIndex != nil {
                                    model.pendingScrollEntryIndex = nil
                                }
                            }
                        }
                        .onChange(of: model.activePada) { _ in
                            if let pending = model.pendingScrollEntryIndex {
                                suppressScrollFollowing()
                                DispatchQueue.main.async {
                                    proxy.scrollTo(pending, anchor: .top)
                                    if model.pendingScrollEntryIndex != nil {
                                        model.pendingScrollEntryIndex = nil
                                    }
                                }
                            }
                        }
                        .onChange(of: model.entries) { _ in
                            suppressScrollFollowing()
                            if let pending = model.pendingScrollEntryIndex {
                                DispatchQueue.main.async {
                                    proxy.scrollTo(pending, anchor: .top)
                                    if model.pendingScrollEntryIndex != nil {
                                        model.pendingScrollEntryIndex = nil
                                    }
                                }
                            }
                        }
                        .onAppear {
                            if let pending = model.pendingScrollEntryIndex ?? model.scrollTargetIndex {
                                suppressScrollFollowing()
                                DispatchQueue.main.async {
                                    proxy.scrollTo(pending, anchor: .top)
                                    if model.pendingScrollEntryIndex != nil {
                                        model.pendingScrollEntryIndex = nil
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private func viewGroup(book: BookSummary) -> some View {
        HStack(spacing: 0) {
            Text(t("दृश्यम्", "View"))
                .font(uiFont(11.5, weight: .semibold))
                .foregroundColor(pal.muted)
                .padding(.horizontal, 9)
                .frame(maxHeight: .infinity)

            groupDivider
            groupToggle(t("मूलम्", "Moola"), on: model.showMoola) { model.showMoola.toggle() }
            groupDivider
            groupToggle(t("भाष्यम्", "Bhashya"), on: model.showBhashya) { model.showBhashya.toggle() }

            if !book.teekaOptions.isEmpty {
                groupDivider
                groupToggle(t("टीका", "Teeka"), on: model.showTeeka) { model.showTeeka.toggle() }
                groupDivider
                groupToggle(t("पार्श्वे", "Side"), on: model.sideBySide) { model.sideBySide.toggle() }
            }
        }
        .frame(height: 28)
        .background(pal.bg)
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(pal.border, lineWidth: 1))
    }

    private var groupDivider: some View {
        Rectangle()
            .frame(width: 1)
            .foregroundColor(pal.border)
    }

    private func groupToggle(_ label: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(uiFont(12.5, weight: .semibold))
                .foregroundColor(on ? pal.accent : pal.text)
                .padding(.horizontal, 10)
                .frame(maxHeight: .infinity)
                .background(on ? pal.accentSoft : Color.clear)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct EntryCardView: View {
    let entry: EntryRecord
    let book: BookSummary
    let pal: AppPalette
    let lang: UILanguage
    let isActive: Bool
    let isBookmarked: Bool
    let showMoola: Bool
    let showBhashya: Bool
    let showTeeka: Bool
    let sideBySide: Bool
    let activeTeekaId: String
    let fontSize: CGFloat
    let lineSpacing: CGFloat
    let hasPrevAdh: Bool
    let hasNextAdh: Bool
    let hasPrevEntry: Bool
    let hasNextEntry: Bool
    let onPrevAdh: () -> Void
    let onNextAdh: () -> Void
    let onPrevEntry: () -> Void
    let onNextEntry: () -> Void
    let onCopy: () -> Void
    let onToggleBookmark: () -> Void

    var teekaText: String {
        entry.teekas[activeTeekaId] ?? entry.teeka
    }

    var teekaName: String {
        book.teekaOptions.first(where: { $0.id == activeTeekaId })?.nameSa ?? t("टीका", "Teeka")
    }

    var body: some View {
        let showBh = showBhashya && !entry.bhashya.isEmpty
        let showTk = showTeeka && !teekaText.isEmpty

        VStack(alignment: .leading, spacing: 12) {
            // Card Header
            HStack(spacing: 6) {
                if !entry.adhikarana.isEmpty {
                    HStack(spacing: 4) {
                        Text(entry.adhikarana)
                            .font(devaFont(12, weight: .bold))
                            .foregroundColor(pal.accent)
                        if hasPrevAdh {
                            Button(action: onPrevAdh) {
                                Text("↑")
                                    .font(devaFont(12, weight: .bold))
                                    .foregroundColor(pal.accent)
                            }
                            .buttonStyle(.plain)
                        }
                        if hasNextAdh {
                            Button(action: onNextAdh) {
                                Text("↓")
                                    .font(devaFont(12, weight: .bold))
                                    .foregroundColor(pal.accent)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(pal.accentSoft)
                    .cornerRadius(6)
                }
                HStack(spacing: 4) {
                    Text(entry.heading.isEmpty ? entry.entryId : entry.heading)
                        .font(devaFont(13, weight: .bold))
                        .foregroundColor(pal.accent)
                    if hasPrevEntry {
                        Button(action: onPrevEntry) {
                            Text("↑")
                                .font(devaFont(12, weight: .bold))
                                .foregroundColor(pal.accent)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1)
                                .background(pal.accentSoft)
                                .cornerRadius(4)
                        }
                        .buttonStyle(.plain)
                    }
                    if hasNextEntry {
                        Button(action: onNextEntry) {
                            Text("↓")
                                .font(devaFont(12, weight: .bold))
                                .foregroundColor(pal.accent)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1)
                                .background(pal.accentSoft)
                                .cornerRadius(4)
                        }
                        .buttonStyle(.plain)
                    }
                }
                Spacer()
                Button(action: onCopy) {
                    HStack(spacing: 5) {
                        Image(systemName: "doc.on.doc")
                            .font(.system(size: 10.5, weight: .semibold))
                        Text(t("प्रतिलिपिः", "Copy"))
                            .font(uiFont(12, weight: .semibold))
                    }
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))
                .help(t("उद्धरणसहितं प्रतिलिपिं करोतु", "Copy with citation"))

                Button(action: onToggleBookmark) {
                    Text(isBookmarked ? "★" : "☆").font(devaFont(14, weight: .bold))
                }
                .buttonStyle(PillButtonStyle(active: isBookmarked, pal: pal))
            }

            if showMoola && !entry.moola.isEmpty {
                Text(entry.moola)
                    .font(devaFont(fontSize * 1.15, weight: .semibold))
                    .lineSpacing(lineSpacing)
                    .textSelection(.enabled)
                    .padding(.bottom, 10)
                Divider().background(pal.border)
            }

            if sideBySide && showBh && showTk {
                HStack(alignment: .top, spacing: 14) {
                    bhashyaBox
                    teekaBox
                }
            } else {
                if showBh { bhashyaBox }
                if showTk { teekaBox }
            }
        }
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(pal.card)
        .cornerRadius(16)
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(isActive ? pal.accent : pal.border, lineWidth: isActive ? 2 : 1)
        )
    }

    var bhashyaBox: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("॥ \(book.proseLabelSa) ॥")
                .font(devaFont(13, weight: .bold))
                .foregroundColor(pal.accent)
            ChunkedDevaText(
                text: entry.bhashya,
                fontSize: fontSize,
                lineSpacing: lineSpacing
            )
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .background(pal.bhashyaBg)
        .cornerRadius(12)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.accent.opacity(0.6), lineWidth: 1))
    }

    var teekaBox: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("॥ \(teekaName) ॥")
                .font(devaFont(13, weight: .bold))
                .foregroundColor(pal.accent)
            ChunkedDevaText(
                text: teekaText,
                fontSize: fontSize,
                lineSpacing: lineSpacing
            )
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .background(pal.bg)
        .cornerRadius(12)
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.border, lineWidth: 1))
    }
}

/// Renders long Devanagari prose in bounded-length paragraphs so SwiftUI/CoreText
/// never hits the long-Text Indic glyph-shaping/ligature breakdown.
struct ChunkedDevaText: View {
    let text: String
    let fontSize: CGFloat
    let lineSpacing: CGFloat

    private var chunks: [String] {
        // Fast path for short strings
        if text.count <= 2000 { return [text] }

        var result: [String] = []
        let paragraphs = text.components(separatedBy: "\n\n")
        for para in paragraphs {
            if para.count <= 2000 {
                result.append(para)
                continue
            }
            for line in para.components(separatedBy: "\n") {
                if line.count <= 2000 {
                    result.append(line)
                    continue
                }
                // Split very long single-line paragraphs on danda boundaries
                var current = ""
                let parts = line.components(separatedBy: "। ")
                for (i, part) in parts.enumerated() {
                    let piece = (i < parts.count - 1) ? (part + "।") : part
                    if current.count + piece.count > 1800 && !current.isEmpty {
                        result.append(current)
                        current = piece
                    } else {
                        current = current.isEmpty ? piece : (current + " " + piece)
                    }
                }
                if !current.isEmpty {
                    result.append(current)
                }
            }
        }
        return result
    }

    var body: some View {
        VStack(alignment: .leading, spacing: lineSpacing + 6) {
            ForEach(Array(chunks.enumerated()), id: \.offset) { _, chunk in
                Text(chunk)
                    .font(devaFont(fontSize))
                    .lineSpacing(lineSpacing)
                    .textSelection(.enabled)
            }
        }
    }
}

struct AaPopover: View {
    @EnvironmentObject var model: AppModel
    let pal: AppPalette
    let lang: UILanguage

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(t("प्रदर्शनम्", "Display"))
                    .font(uiFont(14, weight: .bold))
                Spacer()
                Button { model.showAaPanel = false } label: { Text("✕") }
                    .buttonStyle(PillButtonStyle(active: false, pal: pal))
            }

            VStack(alignment: .leading, spacing: 5) {
                Text(t("भाषा", "Language"))
                    .font(uiFont(10.5, weight: .semibold))
                    .foregroundColor(pal.muted)
                HStack(spacing: 6) {
                    langBtn(.sa)
                    langBtn(.en)
                }
            }

            HStack(spacing: 6) {
                themeBtn(t("स्वतः", "System"), "system")
                themeBtn(t("पत्रम्", "Sepia"), "sepia")
                themeBtn(t("शुक्लम्", "Light"), "light")
                themeBtn(t("रात्रिः", "Dark"), "dark")
            }

            if model.prefs.themeMode == "sepia" {
                VStack(alignment: .leading, spacing: 4) {
                    Text("\(t("पत्रोष्णता", "Sepia warmth")) : \(num(Int(model.prefs.sepiaWarmth * 100)))%")
                        .font(uiFont(12))
                        .foregroundColor(pal.muted)
                    Slider(value: $model.prefs.sepiaWarmth, in: 0...1, step: 0.05)
                        .onChange(of: model.prefs.sepiaWarmth) { _ in model.savePrefs() }
                }
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("\(t("अक्षरप्रमाणम्", "Text size")) : \(num(Int(model.prefs.fontSize)))")
                    .font(uiFont(12))
                    .foregroundColor(pal.muted)
                Slider(value: $model.prefs.fontSize, in: 14...30, step: 1)
                    .onChange(of: model.prefs.fontSize) { _ in model.savePrefs() }
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("\(t("पङ्क्त्यन्तरम्", "Line spacing")) : \(num(Int(model.prefs.lineSpacing)))")
                    .font(uiFont(12))
                    .foregroundColor(pal.muted)
                Slider(value: $model.prefs.lineSpacing, in: 2...14, step: 1)
                    .onChange(of: model.prefs.lineSpacing) { _ in model.savePrefs() }
            }
        }
        .padding(16)
        .frame(width: 340)
        .background(pal.card)
        .cornerRadius(14)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.border, lineWidth: 1))
        .shadow(color: .black.opacity(0.25), radius: 16, y: 8)
    }

    func langBtn(_ language: UILanguage) -> some View {
        let active = model.prefs.lang == language
        return Button {
            model.setLanguage(language)
        } label: {
            Text(language.label).font(uiFont(12.5, weight: .semibold)).frame(maxWidth: .infinity)
        }
        .buttonStyle(PillButtonStyle(active: active, pal: pal, solid: active))
    }

    func themeBtn(_ label: String, _ mode: String) -> some View {
        let active = model.prefs.themeMode == mode
        return Button {
            model.prefs.themeMode = mode
            model.savePrefs()
        } label: {
            Text(label).font(uiFont(12.5, weight: .semibold)).frame(maxWidth: .infinity)
        }
        .buttonStyle(PillButtonStyle(active: active, pal: pal, solid: active))
    }
}

struct SearchSheetView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) var dismiss
    let pal: AppPalette
    let lang: UILanguage

    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                TextField(t("अन्वेषणम् — पदं वा वाक्यं लिखतु...", "Search — type a word or phrase…"), text: $model.searchQuery)
                    .textFieldStyle(.plain)
                    .font(uiFont(15))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(pal.bg)
                    .cornerRadius(10)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(pal.border, lineWidth: 1))
                    .onChange(of: model.searchQuery) { _ in model.runSearch() }

                if model.activeBook != nil {
                    Toggle(t("अस्मिन् ग्रन्थे", "This text only"), isOn: $model.searchCurrentBookOnly)
                        .font(uiFont(12))
                        .onChange(of: model.searchCurrentBookOnly) { _ in model.runSearch() }
                }

                Button { dismiss() } label: {
                    Text(t("पिदधातु", "Close")).font(uiFont(12.5, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))
            }

            HStack {
                Text(t("\(num(model.searchHits.count)) परिणामानि (\(num(String(format: "%.2f", model.searchElapsedMs))) मिलिसेकण्ड्)",
                       "\(model.searchHits.count) results (\(String(format: "%.2f", model.searchElapsedMs)) ms)"))
                    .font(uiFont(12))
                    .foregroundColor(pal.muted)
                Spacer()
                Text(t("गन्तुं परिणामं स्पृशतु", "Select a result to open it"))
                    .font(uiFont(12))
                    .foregroundColor(pal.muted)
            }

            Divider().background(pal.border)

            ScrollView {
                LazyVStack(spacing: 8) {
                    ForEach(model.searchHits) { hit in
                        Button {
                            dismiss()
                            model.openBook(hit.bookId, chapter: hit.chapterNumber, entryIndex: hit.entryIndex)
                        } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                HStack {
                                    Text("\(hit.bookTitleSa) • \(hit.heading.isEmpty ? hit.entryId : hit.heading)")
                                        .font(devaFont(13, weight: .bold))
                                        .foregroundColor(pal.accent)
                                    Spacer()
                                    Text(SanskritFormat.formatDivisionItem(bookId: hit.bookId, collection: hit.collection, number: hit.chapterNumber, english: lang == .en))
                                        .font(uiFont(12))
                                        .foregroundColor(pal.muted)
                                }
                                highlightedSnippet(hit.snippetText)
                                    .font(devaFont(14))
                                    .foregroundColor(pal.text)
                            }
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(pal.bg)
                            .cornerRadius(10)
                            .overlay(RoundedRectangle(cornerRadius: 10).stroke(pal.border, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .padding(16)
        .frame(width: 700, height: 520)
        .background(pal.card)
        .foregroundColor(pal.text)
    }

    func highlightedSnippet(_ raw: String) -> Text {
        var result = Text("")
        var rest = raw[...]
        while let openIdx = rest.firstIndex(of: "«") {
            let before = String(rest[..<openIdx])
            if !before.isEmpty { result = result + Text(before) }
            let afterOpen = rest[rest.index(after: openIdx)...]
            if let closeIdx = afterOpen.firstIndex(of: "»") {
                let match = String(afterOpen[..<closeIdx])
                result = result + Text(match).bold().foregroundColor(pal.accent)
                rest = afterOpen[afterOpen.index(after: closeIdx)...]
            } else {
                result = result + Text(String(afterOpen))
                return result
            }
        }
        if !rest.isEmpty { result = result + Text(String(rest)) }
        return result
    }
}

struct TourOverlay: View {
    @EnvironmentObject var model: AppModel
    @FocusState private var tourFocused: Bool
    let pal: AppPalette
    let step: Int
    let lang: UILanguage

    var alignment: Alignment {
        switch step {
        case 0, 3: return .topLeading
        case 1, 2, 4: return .topTrailing
        default: return .bottomLeading
        }
    }

    var edgePadding: EdgeInsets {
        switch step {
        case 0: return EdgeInsets(top: 72, leading: 260, bottom: 0, trailing: 0)
        case 1: return EdgeInsets(top: 56, leading: 0, bottom: 0, trailing: 185)
        case 2: return EdgeInsets(top: 56, leading: 0, bottom: 0, trailing: 16)
        case 3: return EdgeInsets(top: 280, leading: 268, bottom: 0, trailing: 0)
        case 4: return EdgeInsets(top: 56, leading: 0, bottom: 0, trailing: 260)
        default: return EdgeInsets(top: 0, leading: 260, bottom: 48, trailing: 0)
        }
    }

    var pointer: String {
        (step == 0 || step == 5) ? "← " : "↑ "
    }

    var body: some View {
        let steps = tourSteps()
        let info = steps[step]
        let isLast = step + 1 >= steps.count

        ZStack(alignment: alignment) {
            Color.black.opacity(0.42)
                .ignoresSafeArea()
                .contentShape(Rectangle())
                .onHover { inside in
                    if inside { NSCursor.arrow.set() }
                }
                .onTapGesture { model.nextTourStep() }

            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("\(pointer)\(num(step + 1)) / \(num(steps.count))")
                        .font(uiFont(13, weight: .bold))
                        .foregroundColor(pal.accent)
                    Spacer()
                    Button { model.skipTour() } label: {
                        Text(t("त्यजतु", "Skip")).font(uiFont(12.5, weight: .semibold))
                    }
                    .buttonStyle(PillButtonStyle(active: false, pal: pal))
                }

                Text(info.title)
                    .font(uiFont(19, weight: .bold))
                    .foregroundColor(pal.accent)

                Text(info.desc)
                    .font(uiFont(15))
                    .foregroundColor(pal.text)

                HStack {
                    if step > 0 {
                        Button { model.prevTourStep() } label: {
                            Text(t("← पूर्वम्", "← Back"))
                                .font(uiFont(13.5, weight: .bold))
                        }
                        .buttonStyle(PillButtonStyle(active: true, pal: pal, solid: true))
                    }
                    Spacer()
                    Button { model.nextTourStep() } label: {
                        Text(isLast ? t("समाप्तम् ✓", "Done ✓") : t("अग्रिमम् →", "Next →"))
                            .font(uiFont(13.5, weight: .bold))
                    }
                    .buttonStyle(PillButtonStyle(active: true, pal: pal, solid: true))
                }
            }
            .padding(20)
            .frame(width: 420)
            .background(pal.card)
            .cornerRadius(16)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(pal.accent, lineWidth: 2))
            .shadow(color: .black.opacity(0.35), radius: 20, y: 8)
            .contentShape(Rectangle())
            .onHover { inside in
                if inside { NSCursor.arrow.set() }
            }
            .padding(edgePadding)
        }
        .focusable()
        .focused($tourFocused)
        .onAppear { tourFocused = true }
        .onKeyPress(.leftArrow) {
            model.prevTourStep()
            return .handled
        }
        .onKeyPress(.rightArrow) {
            model.nextTourStep()
            return .handled
        }
        .onKeyPress(.escape) {
            model.skipTour()
            return .handled
        }
    }
}

struct NamasteIcon: View {
    var body: some View {
        Canvas { context, size in
            let sx = size.width / 24.0
            let sy = size.height / 24.0
            let p = { (x: CGFloat, y: CGFloat) in CGPoint(x: x * sx, y: y * sy) }

            var path = Path()
            // Left hand
            path.move(to: p(10.8, 3.2))
            path.addLine(to: p(10.8, 15.8))
            path.addLine(to: p(6.2, 17.8))
            path.addLine(to: p(4.4, 14.6))
            path.addLine(to: p(7.1, 12.8))
            path.addLine(to: p(9.1, 4.4))
            path.addCurve(to: p(10.8, 3.2), control1: p(9.3, 3.6), control2: p(10.0, 3.2))
            path.closeSubpath()

            path.move(to: p(4.4, 14.6))
            path.addLine(to: p(2.9, 15.6))
            path.addLine(to: p(4.9, 19.4))
            path.addLine(to: p(6.7, 18.4))

            // Right hand
            path.move(to: p(13.2, 3.2))
            path.addLine(to: p(13.2, 15.8))
            path.addLine(to: p(17.8, 17.8))
            path.addLine(to: p(19.6, 14.6))
            path.addLine(to: p(16.9, 12.8))
            path.addLine(to: p(14.9, 4.4))
            path.addCurve(to: p(13.2, 3.2), control1: p(14.7, 3.6), control2: p(14.0, 3.2))
            path.closeSubpath()

            path.move(to: p(19.6, 14.6))
            path.addLine(to: p(21.1, 15.6))
            path.addLine(to: p(19.1, 19.4))
            path.addLine(to: p(17.3, 18.4))

            context.stroke(
                path,
                with: .foreground,
                style: StrokeStyle(lineWidth: 1.65 * min(sx, sy), lineCap: .round, lineJoin: .round)
            )
        }
    }
}

struct PillButtonStyle: ButtonStyle {
    let active: Bool
    let pal: AppPalette
    var solid: Bool = false

    func makeBody(configuration: Configuration) -> some View {
        let view = configuration.label
            .padding(.horizontal, 11)
            .padding(.vertical, 6)
            .background(solid ? pal.accentFill : (active ? pal.accentSoft : pal.bg))
            .foregroundColor(solid ? .white : (active ? pal.accent : pal.text))
            .cornerRadius(8)
            .overlay(
                RoundedRectangle(cornerRadius: 8)
                    .stroke((solid || active) ? pal.accent : pal.border, lineWidth: 1)
            )
            .opacity(configuration.isPressed ? 0.8 : 1.0)
            .contentShape(Rectangle())
            .onHover { inside in
                if inside {
                    NSCursor.pointingHand.push()
                } else {
                    NSCursor.pop()
                }
            }

        if #available(macOS 14.0, *) {
            view.focusEffectDisabled()
        } else {
            view
        }
    }
}
