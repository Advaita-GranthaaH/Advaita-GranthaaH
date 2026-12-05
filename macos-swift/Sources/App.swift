import SwiftUI
import AppKit

final class AppModel: ObservableObject {
    let db = AppDatabase()

    @Published var catalog: [BookSummary] = []
    @Published var bookmarks: [BookmarkItem] = []
    @Published var readingState: ReadingState?
    @Published var prefs: UserPrefs

    @Published var activeCollection: String = "prasthana"
    @Published var libraryFilter: String = ""
    @Published var showBookmarks: Bool = false

    @Published var activeBook: BookSummary?
    @Published var chapters: [ChapterSummary] = []
    @Published var activeChapterNum: Int = 1
    @Published var padas: [String] = []
    @Published var activePada: String = ""
    @Published var toc: [TocItem] = []
    @Published var entries: [EntryRecord] = []
    @Published var activeEntryIndex: Int = 0
    @Published var scrollTargetIndex: Int?
    @Published var pendingScrollEntryIndex: Int?

    @Published var showToc: Bool = true
    @Published var sideBySide: Bool = true
    @Published var showMoola: Bool = true
    @Published var showBhashya: Bool = true
    @Published var showTeeka: Bool = true
    @Published var activeTeekaId: String = ""

    @Published var showAaPanel: Bool = false
    @Published var showSearchSheet: Bool = false
    @Published var searchQuery: String = ""
    @Published var searchCurrentBookOnly: Bool = false
    @Published var searchElapsedMs: Double = 0
    @Published var searchHits: [SearchHit] = []

    @Published var tourStep: Int?
    @Published var toastMsg: String = ""

    init() {
        let p = db.getPrefs()
        self.prefs = p
        self.catalog = db.getCatalog()
        self.bookmarks = db.getBookmarks()
        self.readingState = db.getReadingState()
        self.tourStep = p.tourCompleted ? nil : 0
    }

    func savePrefs() {
        db.savePrefs(prefs)
    }

    func openBook(_ bookId: String, chapter: Int? = nil, entryIndex: Int = 0) {
        guard let book = catalog.first(where: { $0.id == bookId }) else { return }
        activeBook = book
        showBookmarks = false
        chapters = db.getChapters(bookId: bookId)
        activeTeekaId = book.teekaOptions.first?.id ?? ""
        let targetChap = chapter ?? chapters.first?.number ?? 1
        loadChapter(targetChap, entryIndex: entryIndex)
    }

    func loadChapter(_ chapterNumber: Int, entryIndex: Int = 0) {
        guard let book = activeBook else { return }
        activeChapterNum = chapterNumber
        activeEntryIndex = entryIndex
        toc = db.getChapterToc(bookId: book.id, chapterNumber: chapterNumber)
        entries = db.getChapterEntries(bookId: book.id, chapterNumber: chapterNumber)

        var seenPadas: [String] = []
        for item in toc where !item.subSection.isEmpty {
            if !seenPadas.contains(item.subSection) {
                seenPadas.append(item.subSection)
            }
        }
        padas = seenPadas
        activePada = toc.first(where: { $0.entryIndex == entryIndex })?.subSection ?? seenPadas.first ?? ""
        pendingScrollEntryIndex = entryIndex
        scrollTargetIndex = entryIndex

        let rs = ReadingState(bookId: book.id, chapterNumber: chapterNumber, entryIndex: entryIndex)
        db.saveReadingState(rs)
        readingState = rs
    }

    func selectPada(_ pada: String) {
        activePada = pada
        if let first = toc.first(where: { $0.subSection == pada }) {
            selectEntry(first.entryIndex)
        }
    }

    func selectEntry(_ idx: Int) {
        activeEntryIndex = idx
        scrollTargetIndex = idx
        if let item = toc.first(where: { $0.entryIndex == idx }), !item.subSection.isEmpty {
            activePada = item.subSection
        }
        if let book = activeBook {
            let rs = ReadingState(bookId: book.id, chapterNumber: activeChapterNum, entryIndex: idx)
            db.saveReadingState(rs)
            readingState = rs
        }
    }

    func hasNextChapter() -> Bool {
        guard let idx = chapters.firstIndex(where: { $0.number == activeChapterNum }) else { return false }
        return idx + 1 < chapters.count
    }

    func hasPrevChapter() -> Bool {
        guard let idx = chapters.firstIndex(where: { $0.number == activeChapterNum }) else { return false }
        return idx > 0
    }

    func nextChapterNumber() -> Int? {
        guard let idx = chapters.firstIndex(where: { $0.number == activeChapterNum }), idx + 1 < chapters.count else { return nil }
        return chapters[idx + 1].number
    }

    func prevChapterNumber() -> Int? {
        guard let idx = chapters.firstIndex(where: { $0.number == activeChapterNum }), idx > 0 else { return nil }
        return chapters[idx - 1].number
    }

    func hasPrevEntry(fromIndex: Int) -> Bool {
        if fromIndex > 0 { return true }
        return hasPrevChapter()
    }

    func jumpToPrevEntry(fromIndex: Int) {
        if fromIndex > 0 {
            selectEntry(entries[fromIndex - 1].entryIndex)
        } else if let prevChap = prevChapterNumber() {
            let prevEntries = db.getChapterEntries(bookId: activeBook?.id ?? "", chapterNumber: prevChap)
            let lastIdx = prevEntries.last?.entryIndex ?? 0
            loadChapter(prevChap, entryIndex: lastIdx)
        }
    }

    func prevAdhikaranaIndex(fromIndex: Int) -> Int? {
        guard fromIndex > 0, fromIndex < entries.count else { return nil }
        let curAdh = entries[fromIndex].adhikarana
        var i = fromIndex - 1
        while i >= 0 {
            let adh = entries[i].adhikarana
            if !adh.isEmpty && adh != curAdh {
                // Find the first entry of that previous Adhikaranam
                var start = i
                while start > 0 && entries[start - 1].adhikarana == adh {
                    start -= 1
                }
                return entries[start].entryIndex
            }
            i -= 1
        }
        return nil
    }

    func hasPrevAdhikarana(fromIndex: Int) -> Bool {
        prevAdhikaranaIndex(fromIndex: fromIndex) != nil || hasPrevChapter()
    }

    func jumpToPrevAdhikarana(fromIndex: Int) {
        if let prevIdx = prevAdhikaranaIndex(fromIndex: fromIndex) {
            selectEntry(prevIdx)
        } else if let prevChap = prevChapterNumber() {
            let prevEntries = db.getChapterEntries(bookId: activeBook?.id ?? "", chapterNumber: prevChap)
            let targetIdx = prevEntries.last(where: { !$0.adhikarana.isEmpty })?.entryIndex ?? prevEntries.last?.entryIndex ?? 0
            loadChapter(prevChap, entryIndex: targetIdx)
        }
    }

    func hasNextEntry(fromIndex: Int) -> Bool {
        if fromIndex + 1 < entries.count { return true }
        return hasNextChapter()
    }

    func jumpToNextEntry(fromIndex: Int) {
        if fromIndex + 1 < entries.count {
            selectEntry(entries[fromIndex + 1].entryIndex)
        } else if let nextChap = nextChapterNumber() {
            loadChapter(nextChap, entryIndex: 0)
        }
    }

    func nextAdhikaranaIndex(fromIndex: Int) -> Int? {
        guard fromIndex < entries.count else { return nil }
        let curAdh = entries[fromIndex].adhikarana
        for i in (fromIndex + 1)..<entries.count {
            let adh = entries[i].adhikarana
            if !adh.isEmpty && adh != curAdh {
                return entries[i].entryIndex
            }
        }
        return nil
    }

    func hasNextAdhikarana(fromIndex: Int) -> Bool {
        nextAdhikaranaIndex(fromIndex: fromIndex) != nil || hasNextChapter()
    }

    func jumpToNextAdhikarana(fromIndex: Int) {
        if let nextIdx = nextAdhikaranaIndex(fromIndex: fromIndex) {
            selectEntry(nextIdx)
        } else if let nextChap = nextChapterNumber() {
            loadChapter(nextChap, entryIndex: 0)
        }
    }

    func hasNextSection() -> Bool {
        if let curIdx = padas.firstIndex(of: activePada), curIdx + 1 < padas.count {
            return true
        }
        return hasNextChapter()
    }

    func hasPrevSection() -> Bool {
        if let curIdx = padas.firstIndex(of: activePada), curIdx > 0 {
            return true
        }
        return hasPrevChapter()
    }

    func jumpToNextSection() {
        if let curIdx = padas.firstIndex(of: activePada), curIdx + 1 < padas.count {
            selectPada(padas[curIdx + 1])
        } else if let nextChap = nextChapterNumber() {
            loadChapter(nextChap, entryIndex: 0)
        }
    }

    func jumpToPrevSection() {
        if let curIdx = padas.firstIndex(of: activePada), curIdx > 0 {
            selectPada(padas[curIdx - 1])
        } else if let prevChap = prevChapterNumber() {
            loadChapter(prevChap, entryIndex: 0)
        }
    }

    func closeBookToLibrary() {
        activeBook = nil
        entries = []
        toc = []
        padas = []
        chapters = []
    }

    func runSearch() {
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        if q.isEmpty {
            searchHits = []
            searchElapsedMs = 0
            return
        }
        let filter = (searchCurrentBookOnly && activeBook != nil) ? activeBook?.id : nil
        let (ms, hits) = db.searchCorpus(rawQuery: q, bookIdFilter: filter, limit: 40)
        searchElapsedMs = ms
        searchHits = hits
    }

    func toggleBookmark(for entry: EntryRecord) {
        guard let book = activeBook else { return }
        let item = BookmarkItem(
            bookId: book.id,
            bookTitleSa: book.titleSa,
            collection: book.collection,
            chapterNumber: activeChapterNum,
            entryIndex: entry.entryIndex,
            entryId: entry.entryId,
            heading: entry.heading,
            moolaPreview: String(entry.moola.prefix(80)).replacingOccurrences(of: "\n", with: " ")
        )
        let added = db.toggleBookmark(item)
        bookmarks = db.getBookmarks()
        showToast(added ? "चिह्नितम्" : "चिह्नं निष्कासितम्")
    }

    func copyWithCitation(_ entry: EntryRecord) {
        guard let book = activeBook else { return }
        var parts: [String] = []
        if !entry.moola.isEmpty { parts.append(entry.moola) }
        if showBhashya && !entry.bhashya.isEmpty {
            parts.append("॥ \(book.proseLabelSa) ॥\n\(entry.bhashya)")
        }
        let tk = entry.teekas[activeTeekaId] ?? entry.teeka
        let tkName = book.teekaOptions.first(where: { $0.id == activeTeekaId })?.nameSa ?? "टीका"
        if showTeeka && !tk.isEmpty {
            parts.append("॥ \(tkName) ॥\n\(tk)")
        }
        parts.append("— \(book.titleSa) (\(entry.entryId))")

        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(parts.joined(separator: "\n\n"), forType: .string)
        showToast("प्रतिलिखितम् — \(book.titleSa)")
    }

    func showToast(_ msg: String) {
        toastMsg = msg
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) { [weak self] in
            if self?.toastMsg == msg {
                self?.toastMsg = ""
            }
        }
    }

    func prevTourStep() {
        guard let s = tourStep, s > 0 else { return }
        tourStep = s - 1
    }

    func nextTourStep() {
        guard let s = tourStep else { return }
        if s + 1 >= 6 {
            tourStep = nil
            prefs.tourCompleted = true
            savePrefs()
        } else {
            tourStep = s + 1
        }
    }

    func skipTour() {
        tourStep = nil
        prefs.tourCompleted = true
        savePrefs()
    }
}

@main
struct AdvaitaGranthaaHApp: App {
    @StateObject private var model = AppModel()
    @Environment(\.openWindow) private var openWindow

    var body: some Scene {
        WindowGroup("अद्वैतग्रन्थाः", id: "main") {
            RootView()
                .environmentObject(model)
                .frame(minWidth: 940, minHeight: 640)
        }
        .defaultSize(width: 1320, height: 860)
        .commands {
            CommandGroup(after: .textEditing) {
                Button("अन्वेषणम्") {
                    model.showSearchSheet = true
                }
                .keyboardShortcut("f", modifiers: .command)
            }
            CommandGroup(replacing: .newItem) {
                Button("नूतनसन्दर्भगवाक्षः") {
                    openWindow(id: "main")
                }
                .keyboardShortcut("n", modifiers: .command)
            }
            CommandMenu("अध्ययनम्") {
                Button("स्वतः") { model.prefs.themeMode = "system"; model.savePrefs() }
                Button("पत्रम्") { model.prefs.themeMode = "sepia"; model.savePrefs() }
                    .keyboardShortcut("1", modifiers: .command)
                Button("शुक्लम्") { model.prefs.themeMode = "light"; model.savePrefs() }
                    .keyboardShortcut("2", modifiers: .command)
                Button("रात्रिः") { model.prefs.themeMode = "dark"; model.savePrefs() }
                    .keyboardShortcut("3", modifiers: .command)
                Divider()
                Button("अक्षरवृद्धिः") {
                    model.prefs.fontSize = min(30, model.prefs.fontSize + 1)
                    model.savePrefs()
                }
                .keyboardShortcut("=", modifiers: .command)
                Button("अक्षरह्रासः") {
                    model.prefs.fontSize = max(14, model.prefs.fontSize - 1)
                    model.savePrefs()
                }
                .keyboardShortcut("-", modifiers: .command)
            }
        }
    }
}
