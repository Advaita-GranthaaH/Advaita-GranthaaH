import SwiftUI

private let collections: [(id: String, label: String)] = [
    ("prasthana", "प्रस्थानत्रयी"),
    ("prakarana", "प्रकरणग्रन्थाः"),
    ("stotra", "स्तोत्राणि"),
    ("shishya", "शिष्यग्रन्थाः"),
]

private let tourSteps: [(title: String, desc: String)] = [
    ("चत्वारः ग्रन्थवर्गाः", "वामपार्श्वे प्रस्थानत्रयी, प्रकरणग्रन्थाः, स्तोत्राणि, शिष्यग्रन्थाः च इति चत्वारः वर्गाः सन्ति ।"),
    ("समग्रग्रन्थान्वेषणम्", "उपरि 'अन्वेषणम्' द्वारा ४० ग्रन्थेषु भाष्य-टीकासहितं द्रुतम् अन्वेषणं कर्तुं शक्यते ।"),
    ("वर्णः अक्षरविन्यासश्च", "‘अआ’ नुत्वा स्वतः, पत्रम्, शुक्लम्, रात्रिः इति वर्णं तथा अक्षरप्रमाणं परिवर्तयतु ।"),
    ("ग्रन्थचयनम्", "कस्यचित् ग्रन्थस्य उपरि स्पृष्ट्वा पठनं प्रारभताम् । प्रत्येकस्य ग्रन्थस्य स्वकीयः विभागः दृश्यते ।"),
    ("पार्श्वे अध्ययनम्", "पठन् ‘पार्श्वे’ इति विकल्पात् श्रीशाङ्करभाष्यं टीकां च पार्श्वयोः युगपत् पठितुं शक्यते ।"),
    ("चिह्नितानि अनुवर्तनं च", "पठिताः श्लोकाः चिह्नयितुं शक्यन्ते, ‘अनुवर्तताम्’ द्वारा पूर्वपठितस्थलं प्रति गन्तुं शक्यते ।"),
]

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.colorScheme) var systemScheme

    var pal: AppPalette {
        AppPalette.resolve(mode: model.prefs.themeMode, warmth: model.prefs.sepiaWarmth, systemScheme: systemScheme)
    }

    var body: some View {
        ZStack(alignment: .topTrailing) {
            pal.bg.ignoresSafeArea()

            if model.activeBook != nil {
                ReaderView(pal: pal)
                    .allowsHitTesting(model.tourStep == nil)
            } else {
                LibraryView(pal: pal)
                    .allowsHitTesting(model.tourStep == nil)
            }

            if model.showAaPanel {
                AaPopover(pal: pal)
                    .padding(.top, 54)
                    .padding(.trailing, 16)
                    .transition(.opacity)
            }

            if let step = model.tourStep {
                TourOverlay(pal: pal, step: step)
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
        .sheet(isPresented: $model.showSearchSheet) {
            SearchSheetView(pal: pal)
                .environmentObject(model)
        }
    }
}

struct LibraryView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.openWindow) var openWindow
    let pal: AppPalette

    var filteredBooks: [BookSummary] {
        let q = model.libraryFilter.trimmingCharacters(in: .whitespacesAndNewlines)
        return model.catalog.filter { b in
            if !q.isEmpty {
                return b.titleSa.contains(q)
            }
            return b.collection == model.activeCollection
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            // Topbar
            HStack(spacing: 10) {
                Text("अद्वैतग्रन्थाः")
                    .font(devaFont(20, weight: .bold))
                    .foregroundColor(pal.accent)
                Text("पूर्णतया अन्तर्जालरहितम्")
                    .font(devaFont(13))
                    .foregroundColor(pal.muted)
                Spacer()
                if let rs = model.readingState {
                    Button {
                        model.openBook(rs.bookId, chapter: rs.chapterNumber, entryIndex: rs.entryIndex)
                    } label: {
                        Text("▶ अनुवर्तताम्")
                            .font(devaFont(13, weight: .semibold))
                    }
                    .buttonStyle(PillButtonStyle(active: model.tourStep == 5, pal: pal))
                }
                Button {
                    model.showSearchSheet = true
                    model.showAaPanel = false
                } label: {
                    Text("🔍 अन्वेषणम् (⌘F)")
                        .font(devaFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: model.tourStep == 1, pal: pal))

                Button {
                    openWindow(id: "main")
                } label: {
                    Text("⧉ सन्दर्भः (⌘N)")
                        .font(devaFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))

                Button {
                    model.showAaPanel.toggle()
                } label: {
                    Text("अआ")
                        .font(devaFont(13, weight: .bold))
                }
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
                        ForEach(collections, id: \.id) { col in
                            let count = model.catalog.filter { $0.collection == col.id }.count
                            let isActive = !model.showBookmarks && model.activeCollection == col.id
                            Button {
                                model.showBookmarks = false
                                model.activeCollection = col.id
                            } label: {
                                HStack {
                                    Text(col.label)
                                        .font(devaFont(15, weight: .bold))
                                    Spacer()
                                    Text(SanskritFormat.toDevaNum(count))
                                        .font(devaFont(13, weight: .semibold))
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

                    Button {
                        model.showBookmarks.toggle()
                    } label: {
                        HStack {
                            Text("★ चिह्नितानि")
                            Spacer()
                            Text(SanskritFormat.toDevaNum(model.bookmarks.count))
                        }
                        .font(devaFont(13, weight: .semibold))
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background((model.showBookmarks || model.tourStep == 5) ? pal.accentSoft : pal.bg)
                        .foregroundColor((model.showBookmarks || model.tourStep == 5) ? pal.accent : pal.text)
                        .cornerRadius(8)
                        .overlay(
                            RoundedRectangle(cornerRadius: 8)
                                .stroke((model.showBookmarks || model.tourStep == 5) ? pal.accent : pal.border, lineWidth: 1)
                        )
                    }
                    .buttonStyle(.plain)

                    Button {
                        model.tourStep = 0
                    } label: {
                        HStack(spacing: 8) {
                            NamasteIcon()
                                .frame(width: 16, height: 16)
                            Text("स्वागत-परिचयः")
                            Spacer()
                        }
                        .font(devaFont(13, weight: .semibold))
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(pal.bg)
                        .foregroundColor(pal.text)
                        .cornerRadius(8)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(pal.border, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }
                .padding(12)
                .frame(width: 244)
                .background(pal.card)
                .overlay(Rectangle().frame(width: 1).foregroundColor(pal.border), alignment: .trailing)

                // Right Main Area
                VStack(spacing: 0) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(model.showBookmarks ? "चिह्नितानि" : (collections.first(where: { $0.id == model.activeCollection })?.label ?? "प्रस्थानत्रयी"))
                                .font(devaFont(18, weight: .bold))
                            Text(model.showBookmarks ? "चिह्निताः मन्त्राः श्लोकाश्च" : "पठनाय ग्रन्थं चिनुत")
                                .font(devaFont(13))
                                .foregroundColor(pal.muted)
                        }
                        Spacer()
                        if !model.showBookmarks {
                            if model.tourStep != nil {
                                Text(model.libraryFilter.isEmpty ? "ग्रन्थान्वेषणम्" : model.libraryFilter)
                                    .font(devaFont(14))
                                    .foregroundColor(model.libraryFilter.isEmpty ? pal.muted : pal.text)
                                    .frame(width: 260, alignment: .leading)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(pal.bg)
                                    .cornerRadius(10)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(pal.border, lineWidth: 1))
                            } else {
                                TextField("ग्रन्थान्वेषणम्", text: $model.libraryFilter)
                                    .textFieldStyle(.plain)
                                    .font(devaFont(14))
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
                                    BookCard(book: book, pal: pal, highlighted: model.tourStep == 3 && idx == 0) {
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
                Text("चिह्नितानि न सन्ति । पठन् ☆ नुदतु ।")
                    .font(devaFont(15))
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
                                Text(SanskritFormat.formatDivisionItem(bookId: bm.bookId, collection: bm.collection, number: bm.chapterNumber))
                                    .font(devaFont(12))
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
    var highlighted: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(alignment: .top) {
                    Text(book.titleSa)
                        .font(devaFont(18, weight: .bold))
                        .foregroundColor(pal.text)
                    Spacer()
                    if !book.teekaOptions.isEmpty {
                        Text("+\(SanskritFormat.toDevaNum(book.teekaOptions.count)) व्याख्या")
                            .font(devaFont(11, weight: .bold))
                            .foregroundColor(pal.accent)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(pal.accentSoft)
                            .cornerRadius(999)
                    }
                }
                Text(SanskritFormat.formatDivisionCount(bookId: book.id, collection: book.collection, count: book.chapterCount))
                    .font(devaFont(13.5))
                    .foregroundColor(pal.muted)
                Text(book.authorSa)
                    .font(devaFont(13))
                    .foregroundColor(pal.muted)
                if !book.teekaOptions.isEmpty {
                    Text(book.teekaOptions.map(\.nameSa).joined(separator: " • "))
                        .font(devaFont(12))
                        .foregroundColor(pal.accent)
                        .lineLimit(2)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, minHeight: 132, alignment: .topLeading)
            .background(pal.card)
            .cornerRadius(14)
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(highlighted ? pal.accent : pal.border, lineWidth: highlighted ? 2 : 1)
            )
        }
        .buttonStyle(.plain)
    }
}

struct ReaderView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.openWindow) var openWindow
    let pal: AppPalette

    var visibleToc: [TocItem] {
        if model.padas.isEmpty || model.activePada.isEmpty {
            return model.toc
        }
        return model.toc.filter { $0.subSection == model.activePada || $0.subSection.isEmpty }
    }

    var visibleEntries: [(pos: Int, entry: EntryRecord)] {
        let enumerated = model.entries.enumerated().map { (pos: $0.offset, entry: $0.element) }
        if model.padas.count <= 1 || model.activePada.isEmpty {
            return enumerated
        }
        return enumerated.filter { $0.entry.subSection == model.activePada || $0.entry.subSection.isEmpty }
    }

    var bookmarkedIndices: Set<Int> {
        guard let book = model.activeBook else { return [] }
        return Set(
            model.bookmarks
                .filter { $0.bookId == book.id && $0.chapterNumber == model.activeChapterNum }
                .map(\.entryIndex)
        )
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
                    Text("← ग्रन्थालयः").font(devaFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))

                Button { model.showToc.toggle() } label: {
                    Text(model.showToc ? "☰ सूचीं गोपयतु" : "☰ सूचीं दर्शयतु")
                        .font(devaFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: true, pal: pal))

                VStack(alignment: .leading, spacing: 1) {
                    Text(book.titleSa).font(devaFont(15, weight: .bold)).lineLimit(1)
                    Text(chapTitle).font(devaFont(12)).foregroundColor(pal.accent).lineLimit(1)
                }

                Spacer()

                Button { model.showMoola.toggle() } label: { Text("मूलम्").font(devaFont(13, weight: .semibold)) }
                    .buttonStyle(PillButtonStyle(active: model.showMoola, pal: pal))
                Button { model.showBhashya.toggle() } label: { Text("भाष्यम्").font(devaFont(13, weight: .semibold)) }
                    .buttonStyle(PillButtonStyle(active: model.showBhashya, pal: pal))

                if !book.teekaOptions.isEmpty {
                    Button { model.showTeeka.toggle() } label: { Text("टीका").font(devaFont(13, weight: .semibold)) }
                        .buttonStyle(PillButtonStyle(active: model.showTeeka, pal: pal))
                    Button { model.sideBySide.toggle() } label: { Text("पार्श्वे").font(devaFont(13, weight: .semibold)) }
                        .buttonStyle(PillButtonStyle(active: model.sideBySide, pal: pal, solid: model.sideBySide))
                }

                Button { model.showSearchSheet = true; model.showAaPanel = false } label: {
                    Text("🔍 अन्वेषणम्").font(devaFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))

                Button { openWindow(id: "main") } label: {
                    Text("⧉ सन्दर्भः").font(devaFont(13, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))

                Button { model.showAaPanel.toggle() } label: {
                    Text("अआ").font(devaFont(13, weight: .bold))
                }
                .buttonStyle(PillButtonStyle(active: true, pal: pal))
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 9)
            .background(pal.card)
            .overlay(Rectangle().frame(height: 1).foregroundColor(pal.border), alignment: .bottom)

            HStack(spacing: 0) {
                // Left TOC Pane with Chapter + Pada + Adhikarana + Sutra/Mantra
                if model.showToc {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("विषयसूची")
                            .font(devaFont(13, weight: .bold))
                            .foregroundColor(pal.accent)

                        // Chapter Pills
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(model.chapters) { ch in
                                    let active = ch.number == model.activeChapterNum
                                    Button {
                                        model.loadChapter(ch.number)
                                    } label: {
                                        Text(SanskritFormat.toDevaNum(ch.number))
                                            .font(devaFont(13, weight: .bold))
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
                                Text("व्याख्याः :")
                                    .font(devaFont(12, weight: .semibold))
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
                                    Text(book.id == "brahmasutra" ? "↑ पूर्वः पादः" : "↑ पूर्वः विभागः")
                                        .font(devaFont(12, weight: .bold))
                                }
                                .buttonStyle(PillButtonStyle(active: false, pal: pal))
                            }
                            if model.hasNextSection() {
                                Button {
                                    model.jumpToNextSection()
                                } label: {
                                    Text(book.id == "brahmasutra" ? "अग्रिमः पादः ↓" : "अग्रिमः विभागः ↓")
                                        .font(devaFont(12, weight: .bold))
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
                                    .id(entry.entryIndex)
                                }

                                // Bottom Prev / Next Bar (steps through padas/sections first, then chapters)
                                HStack {
                                    if model.hasPrevSection() {
                                        Button { model.jumpToPrevSection() } label: {
                                            Text(model.padas.count > 1 ? (book.id == "brahmasutra" ? "← पूर्वः पादः" : "← पूर्वः विभागः") : "← पूर्वः")
                                                .font(devaFont(13, weight: .bold))
                                        }
                                        .buttonStyle(PillButtonStyle(active: false, pal: pal))
                                    }
                                    Spacer()
                                    if model.hasNextSection() {
                                        Button { model.jumpToNextSection() } label: {
                                            Text(model.padas.count > 1 ? (book.id == "brahmasutra" ? "अग्रिमः पादः →" : "अग्रिमः विभागः →") : "अग्रिमः →")
                                                .font(devaFont(13, weight: .bold))
                                        }
                                        .buttonStyle(PillButtonStyle(active: true, pal: pal, solid: true))
                                    }
                                }
                                .padding(.top, 8)
                            }
                            .padding(20)
                            .frame(maxWidth: .infinity)
                        }
                        .onChange(of: model.scrollTargetIndex) { target in
                            if let target {
                                proxy.scrollTo(target, anchor: .top)
                                if model.pendingScrollEntryIndex != nil {
                                    model.pendingScrollEntryIndex = nil
                                }
                            }
                        }
                        .onChange(of: model.activePada) { _ in
                            if let pending = model.pendingScrollEntryIndex {
                                DispatchQueue.main.async {
                                    proxy.scrollTo(pending, anchor: .top)
                                    if model.pendingScrollEntryIndex != nil {
                                        model.pendingScrollEntryIndex = nil
                                    }
                                }
                            }
                        }
                        .onChange(of: model.entries) { _ in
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
}

struct EntryCardView: View {
    let entry: EntryRecord
    let book: BookSummary
    let pal: AppPalette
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
        book.teekaOptions.first(where: { $0.id == activeTeekaId })?.nameSa ?? "टीका"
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
                    Text("⧉ प्रतिलिपिः").font(devaFont(12, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))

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

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("वर्णः अक्षरविन्यासश्च")
                    .font(devaFont(14, weight: .bold))
                Spacer()
                Button { model.showAaPanel = false } label: { Text("✕") }
                    .buttonStyle(PillButtonStyle(active: false, pal: pal))
            }

            HStack(spacing: 6) {
                themeBtn("स्वतः", "system")
                themeBtn("पत्रम्", "sepia")
                themeBtn("शुक्लम्", "light")
                themeBtn("रात्रिः", "dark")
            }

            if model.prefs.themeMode == "sepia" {
                VStack(alignment: .leading, spacing: 4) {
                    Text("पत्रोष्णता : \(SanskritFormat.toDevaNum(Int(model.prefs.sepiaWarmth * 100)))%")
                        .font(devaFont(12))
                        .foregroundColor(pal.muted)
                    Slider(value: $model.prefs.sepiaWarmth, in: 0...1, step: 0.05)
                        .onChange(of: model.prefs.sepiaWarmth) { _ in model.savePrefs() }
                }
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("अक्षरप्रमाणम् : \(SanskritFormat.toDevaNum(Int(model.prefs.fontSize)))")
                    .font(devaFont(12))
                    .foregroundColor(pal.muted)
                Slider(value: $model.prefs.fontSize, in: 14...30, step: 1)
                    .onChange(of: model.prefs.fontSize) { _ in model.savePrefs() }
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("पङ्क्त्यन्तरम् : \(SanskritFormat.toDevaNum(Int(model.prefs.lineSpacing)))")
                    .font(devaFont(12))
                    .foregroundColor(pal.muted)
                Slider(value: $model.prefs.lineSpacing, in: 2...14, step: 1)
                    .onChange(of: model.prefs.lineSpacing) { _ in model.savePrefs() }
            }
        }
        .padding(16)
        .frame(width: 310)
        .background(pal.card)
        .cornerRadius(14)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.border, lineWidth: 1))
        .shadow(color: .black.opacity(0.25), radius: 16, y: 8)
    }

    func themeBtn(_ label: String, _ mode: String) -> some View {
        let active = model.prefs.themeMode == mode
        return Button {
            model.prefs.themeMode = mode
            model.savePrefs()
        } label: {
            Text(label).font(devaFont(12.5, weight: .semibold)).frame(maxWidth: .infinity)
        }
        .buttonStyle(PillButtonStyle(active: active, pal: pal, solid: active))
    }
}

struct SearchSheetView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) var dismiss
    let pal: AppPalette

    var body: some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                TextField("अन्वेषणम् — पदं वा वाक्यं लिखतु...", text: $model.searchQuery)
                    .textFieldStyle(.plain)
                    .font(devaFont(15))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(pal.bg)
                    .cornerRadius(10)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(pal.border, lineWidth: 1))
                    .onChange(of: model.searchQuery) { _ in model.runSearch() }

                if model.activeBook != nil {
                    Toggle("अस्मिन् ग्रन्थे", isOn: $model.searchCurrentBookOnly)
                        .font(devaFont(12))
                        .onChange(of: model.searchCurrentBookOnly) { _ in model.runSearch() }
                }

                Button { dismiss() } label: {
                    Text("पिदधातु").font(devaFont(12.5, weight: .semibold))
                }
                .buttonStyle(PillButtonStyle(active: false, pal: pal))
            }

            HStack {
                Text("\(SanskritFormat.toDevaNum(model.searchHits.count)) परिणामानि (\(SanskritFormat.toDevaNum(String(format: "%.2f", model.searchElapsedMs))) मिलिसेकण्ड्)")
                    .font(devaFont(12))
                    .foregroundColor(pal.muted)
                Spacer()
                Text("गन्तुं परिणामं स्पृशतु")
                    .font(devaFont(12))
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
                                    Text(SanskritFormat.formatDivisionItem(bookId: hit.bookId, collection: hit.collection, number: hit.chapterNumber))
                                        .font(devaFont(12))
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
        let info = tourSteps[step]
        let isLast = step + 1 >= tourSteps.count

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
                    Text("\(pointer)\(SanskritFormat.toDevaNum(step + 1)) / \(SanskritFormat.toDevaNum(tourSteps.count))")
                        .font(devaFont(13, weight: .bold))
                        .foregroundColor(pal.accent)
                    Spacer()
                    Button { model.skipTour() } label: {
                        Text("त्यजतु").font(devaFont(12.5, weight: .semibold))
                    }
                    .buttonStyle(PillButtonStyle(active: false, pal: pal))
                }

                Text(info.title)
                    .font(devaFont(19, weight: .bold))
                    .foregroundColor(pal.accent)

                Text(info.desc)
                    .font(devaFont(15))
                    .foregroundColor(pal.text)

                HStack {
                    if step > 0 {
                        Button { model.prevTourStep() } label: {
                            Text("← पूर्वम्")
                                .font(devaFont(13.5, weight: .bold))
                        }
                        .buttonStyle(PillButtonStyle(active: true, pal: pal, solid: true))
                    }
                    Spacer()
                    Button { model.nextTourStep() } label: {
                        Text(isLast ? "समाप्तम् ✓" : "अग्रिमम् →")
                            .font(devaFont(13.5, weight: .bold))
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
