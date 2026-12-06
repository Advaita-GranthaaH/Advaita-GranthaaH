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
            pendingScrollEntryIndex = first.entryIndex
            selectEntry(first.entryIndex)
        }
    }

    func selectEntry(_ idx: Int) {
        activeEntryIndex = idx
        scrollTargetIndex = idx
        if let item = toc.first(where: { $0.entryIndex == idx }), !item.subSection.isEmpty {
            if activePada != item.subSection {
                activePada = item.subSection
                pendingScrollEntryIndex = idx
            }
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

final class AppDelegate: NSObject, NSApplicationDelegate, NSMenuDelegate {
    private var observers: [NSObjectProtocol] = []
    weak var model: AppModel?
    var openNewWindow: (() -> Void)?

    func applicationDidFinishLaunching(_ notification: Notification) {
        NSWindow.allowsAutomaticWindowTabbing = false
        let nc = NotificationCenter.default
        observers.append(
            nc.addObserver(forName: NSMenu.didBeginTrackingNotification, object: nil, queue: .main) { [weak self] _ in
                self?.pruneMainMenu()
                DispatchQueue.main.async { self?.pruneMainMenu() }
            }
        )
        observers.append(
            nc.addObserver(forName: NSWindow.didBecomeKeyNotification, object: nil, queue: .main) { [weak self] _ in
                self?.schedulePrune()
            }
        )
        observers.append(
            nc.addObserver(forName: NSWindow.didBecomeMainNotification, object: nil, queue: .main) { [weak self] _ in
                self?.schedulePrune()
            }
        )
        schedulePrune()
    }

    func applicationDidBecomeActive(_ notification: Notification) {
        schedulePrune()
    }

    deinit {
        for obs in observers {
            NotificationCenter.default.removeObserver(obs)
        }
    }

    private func schedulePrune() {
        pruneMainMenu()
        DispatchQueue.main.async { [weak self] in
            self?.pruneMainMenu()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { [weak self] in
            self?.pruneMainMenu()
        }
    }

    private func pruneMainMenu() {
        guard let mainMenu = NSApp.mainMenu else { return }

        if mainMenu.items.count == 5,
           mainMenu.items[0].submenu?.identifier == NSUserInterfaceItemIdentifier("ag.app.menu"),
           mainMenu.items[1].submenu?.identifier == NSUserInterfaceItemIdentifier("ag.file.menu"),
           mainMenu.items[2].submenu?.identifier == NSUserInterfaceItemIdentifier("ag.edit.menu"),
           mainMenu.items[3].title == "प्रदर्शनम् (Display)",
           mainMenu.items[4].submenu?.identifier == NSUserInterfaceItemIdentifier("ag.window.menu") {
            return
        }

        // Remove unnecessary top-level menus (View, Help, Format, etc.).
        // Keep: App (index 0), File, Edit, अध्ययनम्, Window.
        let keepIdentifiers: Set<String> = [
            "com.apple.menu.application",
            "com.apple.menu.file",
            "com.apple.menu.edit",
            "com.apple.menu.window"
        ]
        for item in mainMenu.items.reversed() {
            let id = item.identifier?.rawValue ?? ""
            let title = item.title
            if title.hasPrefix("प्रदर्शनम्") || item == mainMenu.items.first || keepIdentifiers.contains(id) {
                continue
            }
            if ["File", "Edit", "Window", "सञ्चिका (File)", "सम्पादनम् (Edit)", "गवाक्षः (Window)"].contains(title) {
                continue
            }
            mainMenu.removeItem(item)
        }

        // 1. App Menu (अद्वैतग्रन्थाः)
        if let appItem = mainMenu.items.first {
            appItem.title = "अद्वैतग्रन्थाः"
            let agAppID = NSUserInterfaceItemIdentifier("ag.app.menu")
            if appItem.submenu?.identifier != agAppID {
                let cleanApp = NSMenu(title: "अद्वैतग्रन्थाः")
                cleanApp.identifier = agAppID

                let aboutItem = NSMenuItem(title: "अद्वैतग्रन्थाः विषये (About)", action: #selector(NSApplication.orderFrontStandardAboutPanel(_:)), keyEquivalent: "")
                let hideItem = NSMenuItem(title: "अद्वैतग्रन्थाः गोपयतु (Hide)", action: #selector(NSApplication.hide(_:)), keyEquivalent: "h")
                let hideOthersItem = NSMenuItem(title: "अन्यानि गोपयतु (Hide Others)", action: #selector(NSApplication.hideOtherApplications(_:)), keyEquivalent: "h")
                hideOthersItem.keyEquivalentModifierMask = [.command, .option]
                let showAllItem = NSMenuItem(title: "सर्वाणि दर्शयतु (Show All)", action: #selector(NSApplication.unhideAllApplications(_:)), keyEquivalent: "")
                let quitItem = NSMenuItem(title: "अद्वैतग्रन्थाः समापयतु (Quit)", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q")

                cleanApp.addItem(aboutItem)
                cleanApp.addItem(.separator())
                cleanApp.addItem(hideItem)
                cleanApp.addItem(hideOthersItem)
                cleanApp.addItem(showAllItem)
                cleanApp.addItem(.separator())
                cleanApp.addItem(quitItem)

                appItem.submenu = cleanApp
            }
        }

        // 2. File Menu (सञ्चिका (File))
        let agFileID = NSUserInterfaceItemIdentifier("ag.file.menu")
        let fileItem: NSMenuItem
        if let existingFile = mainMenu.items.first(where: {
            $0.identifier?.rawValue == "com.apple.menu.file" || $0.title == "File" || $0.title.hasPrefix("सञ्चिका")
        }) {
            fileItem = existingFile
        } else {
            fileItem = NSMenuItem(title: "सञ्चिका (File)", action: nil, keyEquivalent: "")
            mainMenu.insertItem(fileItem, at: min(1, mainMenu.items.count))
        }
        fileItem.title = "सञ्चिका (File)"
        if fileItem.submenu?.identifier != agFileID {
            let cleanFile = NSMenu(title: "सञ्चिका (File)")
            cleanFile.identifier = agFileID

            let newWinItem = NSMenuItem(title: "नूतनसन्दर्भगवाक्षः (New Window)", action: #selector(openNewWindowMenu(_:)), keyEquivalent: "n")
            newWinItem.target = self
            let closeItem = NSMenuItem(title: "गवाक्षं पिदधातु (Close)", action: #selector(NSWindow.performClose(_:)), keyEquivalent: "w")

            cleanFile.addItem(newWinItem)
            cleanFile.addItem(closeItem)
            fileItem.submenu = cleanFile
        }

        // 3. Edit Menu (सम्पादनम् (Edit))
        if let editItem = mainMenu.items.first(where: {
            $0.identifier?.rawValue == "com.apple.menu.edit" || $0.title == "Edit" || $0.title.hasPrefix("सम्पादनम्")
        }) {
            editItem.title = "सम्पादनम् (Edit)"
            let agEditID = NSUserInterfaceItemIdentifier("ag.edit.menu")
            if editItem.submenu?.identifier != agEditID {
                let cleanEdit = NSMenu(title: "सम्पादनम् (Edit)")
                cleanEdit.identifier = agEditID

                let cut = NSMenuItem(title: "कर्तयतु (Cut)", action: #selector(NSText.cut(_:)), keyEquivalent: "x")
                let copy = NSMenuItem(title: "प्रतिलिपिः (Copy)", action: #selector(NSText.copy(_:)), keyEquivalent: "c")
                let paste = NSMenuItem(title: "आरोपयतु (Paste)", action: #selector(NSText.paste(_:)), keyEquivalent: "v")
                let del = NSMenuItem(title: "मार्जयतु (Delete)", action: #selector(NSText.delete(_:)), keyEquivalent: "")
                let selAll = NSMenuItem(title: "सर्वं चिनुतु (Select All)", action: #selector(NSText.selectAll(_:)), keyEquivalent: "a")
                let findItem = NSMenuItem(title: "अन्वेषणम् (Find)", action: #selector(openSearchMenu(_:)), keyEquivalent: "f")
                findItem.target = self

                cleanEdit.addItem(cut)
                cleanEdit.addItem(copy)
                cleanEdit.addItem(paste)
                cleanEdit.addItem(del)
                cleanEdit.addItem(selAll)
                cleanEdit.addItem(.separator())
                cleanEdit.addItem(findItem)
                editItem.submenu = cleanEdit
            }
        }

        // 4. Window Menu (गवाक्षः (Window))
        if let winItem = mainMenu.items.first(where: {
            $0.identifier?.rawValue == "com.apple.menu.window" || $0.title == "Window" || $0.title.hasPrefix("गवाक्षः")
        }) {
            winItem.title = "गवाक्षः (Window)"
            let agWinID = NSUserInterfaceItemIdentifier("ag.window.menu")
            if winItem.submenu?.identifier != agWinID {
                let cleanWin = NSMenu(title: "गवाक्षः (Window)")
                cleanWin.identifier = agWinID

                let minItem = NSMenuItem(title: "न्यूनतमम् (Minimize)", action: #selector(NSWindow.performMiniaturize(_:)), keyEquivalent: "m")
                let zoomItem = NSMenuItem(title: "विस्तारः (Zoom)", action: #selector(NSWindow.performZoom(_:)), keyEquivalent: "")
                let fsItem = NSMenuItem(title: "पूर्णपटलम् (Full Screen)", action: #selector(toggleKeyWindowFullScreen(_:)), keyEquivalent: "f")
                fsItem.target = self
                fsItem.keyEquivalentModifierMask = [.command, .control]
                let frontItem = NSMenuItem(title: "सर्वाणि पुरतः (Bring All to Front)", action: #selector(NSApplication.arrangeInFront(_:)), keyEquivalent: "")

                cleanWin.addItem(minItem)
                cleanWin.addItem(zoomItem)
                cleanWin.addItem(fsItem)
                cleanWin.addItem(.separator())
                cleanWin.addItem(frontItem)

                winItem.submenu = cleanWin
                cleanWin.delegate = self
                NSApp.windowsMenu = cleanWin
            } else {
                winItem.submenu?.delegate = self
            }
        }
    }

    @objc private func openNewWindowMenu(_ sender: Any?) {
        openNewWindow?()
    }

    @objc private func openSearchMenu(_ sender: Any?) {
        model?.showSearchSheet = true
    }

    @objc private func toggleKeyWindowFullScreen(_ sender: Any?) {
        NSApp.keyWindow?.toggleFullScreen(nil)
    }

    func menuWillOpen(_ menu: NSMenu) {
        guard menu.identifier == NSUserInterfaceItemIdentifier("ag.window.menu") else { return }
        let isFullScreen = NSApp.keyWindow?.styleMask.contains(.fullScreen) == true
        for item in menu.items.reversed() {
            if item.isSeparatorItem { continue }
            if item.submenu != nil {
                menu.removeItem(item)
                continue
            }
            let t = item.title
            let action = item.action
            if action == #selector(NSWindow.performMiniaturize(_:)) || t.hasPrefix("न्यूनतमम्") {
                item.title = "न्यूनतमम् (Minimize)"
            } else if action == #selector(NSWindow.performZoom(_:)) || t.hasPrefix("विस्तारः") {
                item.title = "विस्तारः (Zoom)"
            } else if action == #selector(toggleKeyWindowFullScreen(_:)) {
                item.title = isFullScreen ? "पूर्णपटलात् बहिः (Exit Full Screen)" : "पूर्णपटलम् (Full Screen)"
            } else if action == #selector(NSWindow.toggleFullScreen(_:)) || t.contains("Full Screen") {
                menu.removeItem(item)
            } else if action == #selector(NSApplication.arrangeInFront(_:)) || t.hasPrefix("सर्वाणि पुरतः") {
                item.title = "सर्वाणि पुरतः (Bring All to Front)"
            } else if t == "Fill" || t == "Center" || t == "Remove Window from Set" || t.hasPrefix("Move ") || t.hasPrefix("Tile ") {
                menu.removeItem(item)
            } else if action == NSSelectorFromString("makeKeyAndOrderFront:") || (action == nil && item.target == nil) {
                continue
            } else if action != nil && t != "अद्वैतग्रन्थाः" {
                menu.removeItem(item)
            }
        }
        collapseSeparators(in: menu)
    }

    private func collapseSeparators(in menu: NSMenu) {
        var prevWasSep = true
        for item in menu.items {
            if item.isSeparatorItem {
                if prevWasSep {
                    menu.removeItem(item)
                } else {
                    prevWasSep = true
                }
            } else {
                prevWasSep = false
            }
        }
        if let last = menu.items.last, last.isSeparatorItem {
            menu.removeItem(last)
        }
    }
}

private struct PrunedAppMenuCommands: Commands {
    var body: some Commands {
        CommandGroup(replacing: .appSettings) {}
        CommandGroup(replacing: .systemServices) {}
        CommandGroup(replacing: .saveItem) {}
        CommandGroup(replacing: .importExport) {}
        CommandGroup(replacing: .printItem) {}
    }
}

private struct PrunedEditViewHelpCommands: Commands {
    var body: some Commands {
        CommandGroup(replacing: .undoRedo) {}
        CommandGroup(replacing: .textFormatting) {}
        CommandGroup(replacing: .toolbar) {}
        CommandGroup(replacing: .sidebar) {}
        CommandGroup(replacing: .help) {}
    }
}

@main
struct AdvaitaGranthaaHApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    // Keep as a plain reference (not @StateObject) so App.body/.commands never
    // re-evaluate and flash/rebuild NSApp.mainMenu on reading-state updates.
    private let model = AppModel()
    @Environment(\.openWindow) private var openWindow

    var body: some Scene {
        WindowGroup("अद्वैतग्रन्थाः", id: "main") {
            RootView()
                .environmentObject(model)
                .frame(minWidth: 940, minHeight: 640)
                .onAppear {
                    appDelegate.model = model
                    appDelegate.openNewWindow = { openWindow(id: "main") }
                }
        }
        .defaultSize(width: 1320, height: 860)
        .commands {
            PrunedAppMenuCommands()
            PrunedEditViewHelpCommands()
            CommandGroup(replacing: .newItem) {
                Button("नूतनसन्दर्भगवाक्षः (New Window)") {
                    openWindow(id: "main")
                }
                .keyboardShortcut("n", modifiers: .command)
            }
            CommandGroup(after: .textEditing) {
                Button("अन्वेषणम् (Find)") {
                    model.showSearchSheet = true
                }
                .keyboardShortcut("f", modifiers: .command)
            }
            CommandMenu("प्रदर्शनम् (Display)") {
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
