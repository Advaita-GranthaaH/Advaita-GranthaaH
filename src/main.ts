import { api } from "./api";
import type {
  BookSummary,
  BookmarkItem,
  ChapterPayload,
  ChapterSummary,
  EntryRecord,
  ReadingState,
  SearchResponse,
  TocItem,
} from "./types";

type ThemeMode = "sepia" | "light" | "dark";

const COLLECTIONS = [
  { id: "prasthana", label: "प्रस्थानत्रयी" },
  { id: "prakarana", label: "प्रकरणग्रन्थाः" },
  { id: "stotra", label: "स्तोत्राणि" },
  { id: "shishya", label: "शिष्यग्रन्थाः" },
];

const DEVA_DIGITS = ["०", "१", "२", "३", "४", "५", "६", "७", "८", "९"];
function toDevaNum(val: number | string): string {
  return String(val).replace(/\d/g, (d) => DEVA_DIGITS[Number(d)] ?? d);
}

const VIRTUALIZE_THRESHOLD = 25;
const ESTIMATED_CARD_HEIGHT = 340;
const OVERSCAN = 5;

const state = {
  catalog: [] as BookSummary[],
  bookmarks: [] as BookmarkItem[],
  readingState: null as ReadingState | null,

  collection: "prasthana",
  libraryFilter: "",
  showBookmarksView: false,

  activeBook: null as BookSummary | null,
  chapters: [] as ChapterSummary[],
  activeChapterNum: 1,
  toc: [] as TocItem[],
  chapterPayload: null as ChapterPayload | null, // Disposed on chapter/book switch
  activeEntryIndex: 0,

  showTocPane: true,
  sideBySide: true,
  showMoola: true,
  showBhashya: true,
  showTeeka: true,
  activeTeekaId: "",

  theme: (localStorage.getItem("ag_theme") as ThemeMode) || "sepia",
  sepiaWarmth: Number(localStorage.getItem("ag_sepia_warmth") ?? 50),
  fontSize: Number(localStorage.getItem("ag_font_size") ?? 18),
  lineHeight: Number(localStorage.getItem("ag_line_height") ?? 1.8),

  showAaPopover: false,
  showSearchModal: false,
  searchQuery: "",
  searchCurrentBookOnly: false,
  searchResult: null as SearchResponse | null,
  toastMsg: "",
};

const cardHeights = new Map<number, number>();
let toastTimer: number | null = null;

function showToast(msg: string) {
  state.toastMsg = msg;
  renderToast();
  if (toastTimer !== null) window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => {
    state.toastMsg = "";
    renderToast();
  }, 2200);
}

function renderToast() {
  let el = document.getElementById("ag-toast");
  if (!state.toastMsg) {
    el?.remove();
    return;
  }
  if (!el) {
    el = document.createElement("div");
    el.id = "ag-toast";
    el.className = "toast deva";
    document.body.appendChild(el);
  }
  el.textContent = state.toastMsg;
}

function applyTypography() {
  document.body.classList.remove("theme-sepia", "theme-light", "theme-dark");
  document.body.classList.add(`theme-${state.theme}`);
  const root = document.documentElement;
  root.style.setProperty("--reader-font-size", `${state.fontSize}px`);
  root.style.setProperty("--reader-line-height", `${state.lineHeight}`);
  root.style.setProperty("--sepia-warmth", `${state.sepiaWarmth}%`);

  localStorage.setItem("ag_theme", state.theme);
  localStorage.setItem("ag_sepia_warmth", String(state.sepiaWarmth));
  localStorage.setItem("ag_font_size", String(state.fontSize));
  localStorage.setItem("ag_line_height", String(state.lineHeight));
}

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function isBookmarked(bookId: string, chapNum: number, entryIdx: number): boolean {
  return state.bookmarks.some(
    (b) =>
      b.bookId === bookId &&
      b.chapterNumber === chapNum &&
      b.entryIndex === entryIdx
  );
}

async function openBook(bookId: string, chapterNum?: number, entryIdx = 0) {
  const book = state.catalog.find((b) => b.id === bookId);
  if (!book) return;

  // Dispose previous chapter DOM & memory
  state.chapterPayload = null;
  cardHeights.clear();

  state.activeBook = book;
  state.showBookmarksView = false;
  state.activeTeekaId = book.teekaOptions[0]?.id ?? "";
  state.chapters = await api.getChapters(bookId);

  const targetChap =
    chapterNum ?? state.chapters[0]?.number ?? 1;
  await loadChapter(targetChap, entryIdx);
}

async function loadChapter(chapterNumber: number, targetEntryIndex = 0) {
  if (!state.activeBook) return;
  // Dispose previous chapter entries before loading new one
  state.chapterPayload = null;
  cardHeights.clear();

  state.activeChapterNum = chapterNumber;
  state.activeEntryIndex = targetEntryIndex;

  const [toc, payload] = await Promise.all([
    api.getChapterToc(state.activeBook.id, chapterNumber),
    api.getChapterEntries(state.activeBook.id, chapterNumber, 0, 200),
  ]);

  state.toc = toc;
  state.chapterPayload = payload;

  await api.saveReadingState({
    bookId: state.activeBook.id,
    chapterNumber,
    entryIndex: targetEntryIndex,
  });
  state.readingState = {
    bookId: state.activeBook.id,
    chapterNumber,
    entryIndex: targetEntryIndex,
  };

  render();
  if (targetEntryIndex > 0) {
    scrollToEntry(targetEntryIndex);
  }
}

function closeBookToLibrary() {
  state.activeBook = null;
  state.chapterPayload = null;
  state.toc = [];
  state.chapters = [];
  cardHeights.clear();
  render();
}

function getEntryTeekaText(entry: EntryRecord): string {
  if (state.activeTeekaId && entry.teekas[state.activeTeekaId]) {
    return entry.teekas[state.activeTeekaId];
  }
  return entry.teeka || Object.values(entry.teekas)[0] || "";
}

function getActiveTeekaName(): string {
  if (!state.activeBook) return "";
  const found = state.activeBook.teekaOptions.find(
    (t) => t.id === state.activeTeekaId
  );
  return found?.nameSa || state.activeBook.teekaNameSa || "टीका";
}

function renderEntryCardHtml(entry: EntryRecord): string {
  const book = state.activeBook!;
  const teekaText = getEntryTeekaText(entry);
  const teekaName = getActiveTeekaName();
  const bookmarked = isBookmarked(book.id, state.activeChapterNum, entry.entryIndex);
  const isActive = state.activeEntryIndex === entry.entryIndex;

  const showSplit =
    state.sideBySide && state.showBhashya && state.showTeeka && Boolean(teekaText);

  const bhashyaHtml =
    state.showBhashya && entry.bhashya
      ? `
      <div class="bhashya-box">
        <div class="bhashya-bar"></div>
        <div class="prose-inner deva">
          <div class="prose-label">॥ ${escapeHtml(book.proseLabelSa || "श्रीशाङ्करभाष्यम्")} ॥</div>
          <div>${escapeHtml(entry.bhashya)}</div>
        </div>
      </div>`
      : "";

  const teekaHtml =
    state.showTeeka && teekaText
      ? `
      <div class="teeka-box">
        <div class="teeka-bar-accent"></div>
        <div class="prose-inner deva">
          <div class="prose-label">॥ ${escapeHtml(teekaName)} ॥</div>
          <div>${escapeHtml(teekaText)}</div>
        </div>
      </div>`
      : "";

  return `
    <article class="entry-card ${isActive ? "active-card" : ""}" data-entry-idx="${entry.entryIndex}">
      <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;margin-bottom:10px;">
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
          ${
            entry.adhikarana
              ? `<span class="deva" style="font-size:11px;font-weight:700;padding:2px 8px;border-radius:6px;background:var(--accent-soft);color:var(--accent);">${escapeHtml(entry.adhikarana)}</span>`
              : ""
          }
          <span class="deva" style="font-size:12px;font-weight:700;color:var(--accent);">${escapeHtml(entry.heading || entry.entryId)}</span>
        </div>
        <div class="no-print" style="display:flex;align-items:center;gap:6px;">
          <button class="btn deva" data-copy-entry="${entry.entryIndex}" title="उद्धरणसहितं प्रतिलिपिः (⌘C)">⧉ प्रतिलिपिः</button>
          <button class="btn ${bookmarked ? "btn-soft" : ""}" data-bm-entry="${entry.entryIndex}" title="चिह्नयतु (⌘D)">${bookmarked ? "★" : "☆"}</button>
        </div>
      </div>

      ${
        state.showMoola && entry.moola
          ? `<div class="moola-text deva">${escapeHtml(entry.moola)}</div>`
          : ""
      }

      ${
        showSplit
          ? `<div class="parshve-grid">${bhashyaHtml}${teekaHtml}</div>`
          : `<div style="display:flex;flex-direction:column;gap:12px;">${bhashyaHtml}${teekaHtml}</div>`
      }
    </article>
  `;
}

function getEstimatedHeight(idx: number): number {
  return cardHeights.get(idx) ?? ESTIMATED_CARD_HEIGHT;
}

function renderVirtualizedEntries() {
  const host = document.getElementById("reader-entries-host");
  const scroller = document.getElementById("reader-scroll");
  if (!host || !scroller || !state.chapterPayload) return;

  const entries = state.chapterPayload.entries;
  if (entries.length <= VIRTUALIZE_THRESHOLD) {
    host.innerHTML = entries.map(renderEntryCardHtml).join("");
    bindEntryCardActions(host);
    return;
  }

  const scrollTop = scroller.scrollTop;
  const viewH = scroller.clientHeight || 700;

  let acc = 0;
  let startIdx = 0;
  while (startIdx < entries.length && acc + getEstimatedHeight(startIdx) < scrollTop) {
    acc += getEstimatedHeight(startIdx);
    startIdx++;
  }
  const renderStart = Math.max(0, startIdx - OVERSCAN);

  let topSpacer = 0;
  for (let i = 0; i < renderStart; i++) topSpacer += getEstimatedHeight(i);

  let visibleAcc = acc;
  let endIdx = startIdx;
  while (endIdx < entries.length && visibleAcc < scrollTop + viewH) {
    visibleAcc += getEstimatedHeight(endIdx);
    endIdx++;
  }
  const renderEnd = Math.min(entries.length, endIdx + OVERSCAN);

  let bottomSpacer = 0;
  for (let i = renderEnd; i < entries.length; i++) {
    bottomSpacer += getEstimatedHeight(i);
  }

  const sliceHtml = entries
    .slice(renderStart, renderEnd)
    .map(renderEntryCardHtml)
    .join("");

  host.innerHTML = `
    <div style="height:${topSpacer}px"></div>
    ${sliceHtml}
    <div style="height:${bottomSpacer}px"></div>
  `;

  host.querySelectorAll<HTMLElement>("[data-entry-idx]").forEach((el) => {
    const idx = Number(el.dataset.entryIdx);
    const h = el.getBoundingClientRect().height;
    if (h > 0) cardHeights.set(idx, h + 16);
  });

  bindEntryCardActions(host);
}

function scrollToEntry(entryIndex: number) {
  state.activeEntryIndex = entryIndex;
  const scroller = document.getElementById("reader-scroll");
  if (!scroller || !state.chapterPayload) return;

  const entries = state.chapterPayload.entries;
  if (entries.length > VIRTUALIZE_THRESHOLD) {
    let targetTop = 20;
    for (let i = 0; i < entryIndex; i++) targetTop += getEstimatedHeight(i);
    scroller.scrollTop = targetTop;
    renderVirtualizedEntries();
  }

  const card = scroller.querySelector<HTMLElement>(`[data-entry-idx="${entryIndex}"]`);
  card?.scrollIntoView({ behavior: "smooth", block: "start" });

  document.querySelectorAll<HTMLElement>(".toc-item").forEach((el) => {
    el.classList.toggle("active", Number(el.dataset.tocIdx) === entryIndex);
  });
}

async function copyEntryWithCitation(entryIndex: number) {
  if (!state.activeBook || !state.chapterPayload) return;
  const entry = state.chapterPayload.entries.find((e) => e.entryIndex === entryIndex);
  if (!entry) return;

  const parts: string[] = [];
  if (entry.moola) parts.push(entry.moola);
  if (state.showBhashya && entry.bhashya) parts.push(`॥ ${state.activeBook.proseLabelSa} ॥\n${entry.bhashya}`);
  const tk = getEntryTeekaText(entry);
  if (state.showTeeka && tk) parts.push(`॥ ${getActiveTeekaName()} ॥\n${tk}`);
  parts.push(`— ${state.activeBook.titleSa} (${entry.entryId})`);

  await navigator.clipboard.writeText(parts.join("\n\n"));
  showToast(`उद्धरणं प्रतिलिखितम् — ${state.activeBook.titleSa} ${entry.entryId}`);
}

async function toggleBookmarkForEntry(entryIndex: number) {
  if (!state.activeBook || !state.chapterPayload) return;
  const entry = state.chapterPayload.entries.find((e) => e.entryIndex === entryIndex);
  if (!entry) return;

  const added = await api.toggleBookmark({
    bookId: state.activeBook.id,
    bookTitleSa: state.activeBook.titleSa,
    chapterNumber: state.activeChapterNum,
    entryIndex: entry.entryIndex,
    entryId: entry.entryId,
    heading: entry.heading || entry.entryId,
    moolaPreview: entry.moola.slice(0, 90).replace(/\n/g, " "),
    createdAt: "",
  });

  state.bookmarks = await api.getBookmarks();
  showToast(added ? "चिह्नितम्" : "चिह्नं निष्कासितम्");
  renderVirtualizedEntries();
}

function bindEntryCardActions(root: HTMLElement) {
  root.querySelectorAll<HTMLElement>("[data-copy-entry]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      copyEntryWithCitation(Number(btn.dataset.copyEntry));
    });
  });
  root.querySelectorAll<HTMLElement>("[data-bm-entry]").forEach((btn) => {
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      toggleBookmarkForEntry(Number(btn.dataset.bmEntry));
    });
  });
  root.querySelectorAll<HTMLElement>("[data-entry-idx]").forEach((card) => {
    card.addEventListener("click", () => {
      state.activeEntryIndex = Number(card.dataset.entryIdx);
    });
  });
}

function renderLibraryView(): string {
  const q = state.libraryFilter.trim().toLowerCase();
  const books = state.catalog.filter((b) => {
    if (q) {
      return (
        b.titleSa.includes(state.libraryFilter.trim()) ||
        b.titleEn.toLowerCase().includes(q)
      );
    }
    return b.collection === state.collection;
  });

  const activeCol = COLLECTIONS.find((c) => c.id === state.collection) ?? COLLECTIONS[0];
  const counts = new Map<string, number>();
  for (const b of state.catalog) {
    counts.set(b.collection, (counts.get(b.collection) ?? 0) + 1);
  }

  return `
    <div class="topbar">
      <div class="topbar-group">
        <span class="deva" style="font-size:18px;font-weight:700;color:var(--accent);">अद्वैतग्रन्थाः</span>
        <span class="deva" style="font-size:12px;color:var(--muted);">पूर्णतया अन्तर्जालरहितम्</span>
      </div>
      <div class="topbar-group">
        ${
          state.readingState
            ? `<button class="btn btn-soft deva" id="btn-continue">▶ अनुवर्तताम्</button>`
            : ""
        }
        <button class="btn deva" id="btn-open-search">🔍 अन्वेषणम् (⌘F)</button>
        <button class="btn deva" id="btn-new-win" title="नूतनसन्दर्भगवाक्षः (⌘N)">⧉ सन्दर्भः (⌘N)</button>
        <button class="btn btn-soft deva" id="btn-aa">अआ</button>
      </div>
    </div>

    <div class="main-body">
      <aside class="sidebar-left">
        <div style="flex:1;">
          ${COLLECTIONS.map(
            (c) => `
            <button class="col-btn ${!state.showBookmarksView && state.collection === c.id ? "active" : ""}" data-col="${c.id}">
              <div>
                <div class="deva" style="font-size:14px;font-weight:700;">${c.label}</div>
              </div>
              <span class="deva" style="font-size:12px;font-weight:700;">${toDevaNum(counts.get(c.id) ?? 0)}</span>
            </button>
          `
          ).join("")}
        </div>
        <div style="border-top:1px solid var(--border);padding-top:10px;display:flex;flex-direction:column;gap:6px;">
          <button class="btn ${state.showBookmarksView ? "btn-soft" : ""}" id="btn-bookmarks-tab" style="justify-content:space-between;">
            <span class="deva">★ चिह्नितानि</span>
            <span class="deva">${toDevaNum(state.bookmarks.length)}</span>
          </button>
        </div>
      </aside>

      <main class="workspace">
        <div style="padding:12px 20px;border-bottom:1px solid var(--border);background:var(--card);display:flex;align-items:center;justify-content:space-between;gap:12px;">
          <div>
            <div class="deva" style="font-size:17px;font-weight:700;">${state.showBookmarksView ? "चिह्नितानि" : activeCol.label}</div>
            <div class="deva" style="font-size:12px;color:var(--muted);">${state.showBookmarksView ? "चिह्निताः मन्त्राः श्लोकाश्च" : "पठनाय ग्रन्थं चिनुत"}</div>
          </div>
          ${
            !state.showBookmarksView
              ? `<input id="lib-filter" type="text" value="${escapeHtml(state.libraryFilter)}" placeholder="ग्रन्थान्वेषणम्" class="deva" style="width:260px;padding:7px 12px;border-radius:10px;border:1px solid var(--border);background:var(--bg);color:var(--text);font-size:12px;outline:none;" />`
              : ""
          }
        </div>

        <div class="scroll-area">
          ${
            state.showBookmarksView
              ? renderBookmarksGrid()
              : `<div class="book-grid">
                  ${books
                    .map(
                      (b) => `
                    <button class="book-card" data-open-book="${b.id}">
                      <div>
                        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                          <div class="deva" style="font-size:16px;font-weight:700;">${escapeHtml(b.titleSa)}</div>
                          ${
                            b.teekaOptions.length
                              ? `<span class="deva" style="font-size:10px;font-weight:700;padding:2px 7px;border-radius:999px;background:var(--accent-soft);color:var(--accent);white-space:nowrap;">+${toDevaNum(b.teekaOptions.length)} व्याख्या</span>`
                              : ""
                          }
                        </div>
                        <div class="deva" style="font-size:13.5px;color:var(--muted);margin-top:4px;">${toDevaNum(b.chapterCount)} अध्यायाः</div>
                        <div class="deva" style="font-size:13px;color:var(--muted);margin-top:4px;">${escapeHtml(b.authorSa)}</div>
                      </div>
                      ${
                        b.teekaOptions.length
                          ? `<div style="display:flex;flex-wrap:wrap;gap:5px;">
                              ${b.teekaOptions.map((t) => `<span class="deva" style="font-size:11.5px;padding:3px 8px;border-radius:6px;background:var(--bg);color:var(--accent);border:1px solid var(--border);">${escapeHtml(t.nameSa)}</span>`).join("")}
                            </div>`
                          : ""
                      }
                    </button>
                  `
                    )
                    .join("")}
                </div>`
          }
        </div>
      </main>
    </div>
  `;
}

function renderBookmarksGrid(): string {
  if (!state.bookmarks.length) {
    return `<div style="text-align:center;padding:60px 20px;color:var(--muted);" class="deva">चिह्नितानि न सन्ति । पठन् ☆ नुदतु ।</div>`;
  }
  return `
    <div style="display:flex;flex-direction:column;gap:10px;max-width:860px;">
      ${state.bookmarks
        .map(
          (bm) => `
        <button class="book-card" data-jump-bm="${bm.bookId}:${bm.chapterNumber}:${bm.entryIndex}">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <span class="deva" style="font-weight:700;color:var(--accent);">${escapeHtml(bm.bookTitleSa)} • ${escapeHtml(bm.heading)}</span>
            <span class="deva" style="font-size:11px;color:var(--muted);">अध्यायः ${toDevaNum(bm.chapterNumber)}</span>
          </div>
          <div class="deva" style="font-size:13px;color:var(--text);">${escapeHtml(bm.moolaPreview)}</div>
        </button>
      `
        )
        .join("")}
    </div>
  `;
}

function renderReaderView(): string {
  const book = state.activeBook!;
  const chap = state.chapters.find((c) => c.number === state.activeChapterNum);

  return `
    <div class="topbar">
      <div class="topbar-group">
        <button class="btn deva" id="btn-back-lib">← ग्रन्थालयः</button>
        <button class="btn btn-soft deva" id="btn-toggle-toc">☰ ${state.showTocPane ? "सूचीं गोपयतु" : "सूचीं दर्शयतु"}</button>
        <div style="min-width:0;">
          <div class="deva" style="font-size:14px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(book.titleSa)}</div>
          <div class="deva" style="font-size:11px;color:var(--accent);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(chap?.titleSa ?? "")}</div>
        </div>
      </div>

      <div class="topbar-group">
        <button class="btn deva ${state.showMoola ? "btn-soft" : ""}" id="btn-layer-moola">मूलम्</button>
        <button class="btn deva ${state.showBhashya ? "btn-soft" : ""}" id="btn-layer-bhashya">भाष्यम्</button>
        ${
          book.teekaOptions.length
            ? `<button class="btn deva ${state.showTeeka ? "btn-soft" : ""}" id="btn-layer-teeka">टीका</button>
               <button class="btn deva ${state.sideBySide ? "btn-accent" : ""}" id="btn-parshve">पार्श्वे</button>`
            : ""
        }
        <button class="btn deva" id="btn-open-search">🔍 अन्वेषणम्</button>
        <button class="btn deva" id="btn-new-win" title="नूतनसन्दर्भगवाक्षः (⌘N)">⧉ सन्दर्भः</button>
        <button class="btn deva" id="btn-print-pdf" title="मुद्रणम् (⌘P)">⎙ मुद्रणम्</button>
        <button class="btn btn-soft deva" id="btn-aa">अआ</button>
      </div>
    </div>

    <div class="main-body">
      ${
        state.showTocPane
          ? `
        <aside class="toc-pane">
          <div class="deva" style="font-size:12px;font-weight:700;color:var(--accent);padding-bottom:6px;border-bottom:1px solid var(--border);">
            विषयसूची
          </div>
          <div class="chapter-pills">
            ${state.chapters
              .map(
                (c) => `
              <button class="chap-pill deva ${c.number === state.activeChapterNum ? "active" : ""}" data-chap="${c.number}" title="${escapeHtml(c.titleSa)}">
                ${toDevaNum(c.number)}
              </button>
            `
              )
              .join("")}
          </div>
          <div class="toc-list">
            ${state.toc
              .map(
                (t) => `
              <button class="toc-item ${t.entryIndex === state.activeEntryIndex ? "active" : ""}" data-toc-idx="${t.entryIndex}">
                ${
                  t.adhikarana
                    ? `<div class="deva" style="font-size:11.5px;font-weight:700;color:var(--accent);">${escapeHtml(t.adhikarana)}</div>`
                    : ""
                }
                <div class="deva" style="font-size:13.5px;font-weight:600;">${escapeHtml(t.heading || t.entryId)}</div>
                <div class="deva" style="font-size:12px;color:var(--muted);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(t.moolaPreview)}</div>
              </button>
            `
              )
              .join("")}
          </div>
        </aside>
      `
          : ""
      }

      <main class="workspace">
        ${
          book.teekaOptions.length && state.showTeeka
            ? `
          <div class="teeka-bar">
            <span class="deva" style="font-size:11px;font-weight:600;color:var(--muted);">व्याख्याः :</span>
            ${book.teekaOptions
              .map(
                (t) => `
              <button class="chip deva ${state.activeTeekaId === t.id ? "active" : ""}" data-teeka-id="${t.id}">
                ${state.activeTeekaId === t.id ? "✓ " : ""}${escapeHtml(t.nameSa)}
              </button>
            `
              )
              .join("")}
          </div>
        `
            : ""
        }

        <div class="scroll-area" id="reader-scroll">
          <div class="reader-container" id="reader-entries-host"></div>
        </div>
      </main>
    </div>
  `;
}

function renderAaPopover(): string {
  if (!state.showAaPopover) return "";
  return `
    <div class="popover-card no-print deva" id="aa-popover">
      <div style="font-size:13px;font-weight:700;margin-bottom:8px;">वर्णः अक्षरविन्यासश्च</div>
      <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;margin-bottom:12px;">
        <button class="btn deva ${state.theme === "sepia" ? "btn-accent" : ""}" data-set-theme="sepia">पत्रम्</button>
        <button class="btn deva ${state.theme === "light" ? "btn-accent" : ""}" data-set-theme="light">शुक्लम्</button>
        <button class="btn deva ${state.theme === "dark" ? "btn-accent" : ""}" data-set-theme="dark">रात्रिः</button>
      </div>

      ${
        state.theme === "sepia"
          ? `
        <div style="margin-bottom:10px;">
          <div style="display:flex;justify-content:space-between;font-size:11px;color:var(--muted);">
            <span>पत्रोष्णता</span><span>${toDevaNum(state.sepiaWarmth)}%</span>
          </div>
          <input id="rng-warmth" type="range" min="0" max="100" value="${state.sepiaWarmth}" style="width:100%;" />
        </div>
      `
          : ""
      }

      <div style="margin-bottom:10px;">
        <div style="display:flex;justify-content:space-between;font-size:11px;color:var(--muted);">
          <span>अक्षरप्रमाणम्</span><span>${toDevaNum(state.fontSize)}</span>
        </div>
        <input id="rng-fontsize" type="range" min="13" max="26" value="${state.fontSize}" style="width:100%;" />
      </div>

      <div>
        <div style="display:flex;justify-content:space-between;font-size:11px;color:var(--muted);">
          <span>पङ्क्त्यन्तरम्</span><span>${toDevaNum(state.lineHeight.toFixed(2))}</span>
        </div>
        <input id="rng-lineheight" type="range" min="1.4" max="2.2" step="0.05" value="${state.lineHeight}" style="width:100%;" />
      </div>
    </div>
  `;
}

function renderSearchModal(): string {
  if (!state.showSearchModal) return "";
  const res = state.searchResult;
  return `
    <div class="modal-backdrop no-print" id="search-backdrop">
      <div class="modal-card">
        <div style="padding:12px 14px;border-bottom:1px solid var(--border);display:flex;align-items:center;gap:8px;">
          <input id="search-modal-input" type="text" class="deva" value="${escapeHtml(state.searchQuery)}"
            placeholder="अन्वेषणम् — पदं वा वाक्यं लिखतु (उदा. ब्रह्मजिज्ञासा)..."
            style="flex:1;padding:8px 12px;border-radius:10px;border:1px solid var(--border);background:var(--bg);color:var(--text);font-size:14px;outline:none;" />
          ${
            state.activeBook
              ? `<label class="deva" style="font-size:11px;display:flex;align-items:center;gap:4px;white-space:nowrap;cursor:pointer;">
                  <input id="chk-cur-book" type="checkbox" ${state.searchCurrentBookOnly ? "checked" : ""} /> अस्मिन् ग्रन्थे
                 </label>`
              : ""
          }
          <button class="btn deva" id="btn-close-search">पिदधातु</button>
        </div>

        <div class="deva" style="padding:6px 14px;font-size:11px;color:var(--muted);border-bottom:1px solid var(--border);display:flex;justify-content:space-between;">
          <span>${res ? `${toDevaNum(res.hits.length)} परिणामानि (${toDevaNum(res.elapsedMs.toFixed(2))} मिलिसेकण्ड्)` : "द्रुतान्वेषणम्"}</span>
          <span>गन्तुं परिणामं स्पृशतु</span>
        </div>

        <div style="flex:1;overflow-y:auto;padding:10px 14px;display:flex;flex-direction:column;gap:8px;">
          ${
            res && res.hits.length
              ? res.hits
                  .map(
                    (h) => `
              <button class="book-card" data-hit="${h.bookId}:${h.chapterNumber}:${h.entryIndex}" style="padding:10px 12px;">
                <div style="display:flex;justify-content:space-between;font-size:11px;color:var(--accent);font-weight:700;">
                  <span class="deva">${escapeHtml(h.bookTitleSa)} • ${escapeHtml(h.heading || h.entryId)}</span>
                  <span class="deva">अध्यायः ${toDevaNum(h.chapterNumber)}</span>
                </div>
                <div class="deva" style="font-size:13px;line-height:1.55;">${h.snippetHtml}</div>
              </button>
            `
                  )
                  .join("")
              : `<div class="deva" style="padding:28px;text-align:center;color:var(--muted);font-size:13px;">${state.searchQuery ? "न किमपि प्राप्तम् ।" : "समग्रग्रन्थेषु अन्वेष्टुं संस्कृतपदं लिखतु ।"}</div>`
          }
        </div>
      </div>
    </div>
  `;
}

async function runSearch() {
  const q = state.searchQuery.trim();
  if (!q) {
    state.searchResult = null;
    renderSearchModalOnly();
    return;
  }
  const filter =
    state.searchCurrentBookOnly && state.activeBook ? state.activeBook.id : null;
  state.searchResult = await api.searchCorpus(q, filter, 40);
  renderSearchModalOnly();
}

function renderSearchModalOnly() {
  const existing = document.getElementById("search-backdrop");
  if (!state.showSearchModal) {
    existing?.remove();
    return;
  }
  const wrapper = document.createElement("div");
  wrapper.innerHTML = renderSearchModal();
  const nextEl = wrapper.firstElementChild!;
  if (existing) existing.replaceWith(nextEl);
  else document.body.appendChild(nextEl);
  bindSearchModalEvents();
}

function bindSearchModalEvents() {
  const input = document.getElementById("search-modal-input") as HTMLInputElement | null;
  if (input) {
    input.focus();
    input.setSelectionRange(input.value.length, input.value.length);
    input.addEventListener("input", () => {
      state.searchQuery = input.value;
      runSearch();
    });
  }
  document.getElementById("chk-cur-book")?.addEventListener("change", (e) => {
    state.searchCurrentBookOnly = (e.target as HTMLInputElement).checked;
    runSearch();
  });
  document.getElementById("btn-close-search")?.addEventListener("click", () => {
    state.showSearchModal = false;
    render();
  });
  document.getElementById("search-backdrop")?.addEventListener("click", (e) => {
    if ((e.target as HTMLElement).id === "search-backdrop") {
      state.showSearchModal = false;
      render();
    }
  });
  document.querySelectorAll<HTMLElement>("[data-hit]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const [bookId, chapStr, idxStr] = (btn.dataset.hit || "").split(":");
      state.showSearchModal = false;
      await openBook(bookId, Number(chapStr), Number(idxStr));
    });
  });
}

function render() {
  applyTypography();
  const app = document.getElementById("app");
  if (!app) return;

  app.innerHTML = `
    <div class="app-shell">
      ${state.activeBook ? renderReaderView() : renderLibraryView()}
    </div>
    ${renderAaPopover()}
    ${renderSearchModal()}
  `;

  if (state.activeBook) {
    renderVirtualizedEntries();
    const scroller = document.getElementById("reader-scroll");
    if (scroller && (state.chapterPayload?.entries.length ?? 0) > VIRTUALIZE_THRESHOLD) {
      scroller.addEventListener("scroll", () => renderVirtualizedEntries(), {
        passive: true,
      });
    }
  }

  bindGlobalEvents();
}

function bindGlobalEvents() {
  document.querySelectorAll<HTMLElement>("[data-col]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.showBookmarksView = false;
      state.collection = btn.dataset.col || "prasthana";
      render();
    });
  });

  document.getElementById("btn-bookmarks-tab")?.addEventListener("click", () => {
    state.showBookmarksView = !state.showBookmarksView;
    render();
  });

  document.querySelectorAll<HTMLElement>("[data-jump-bm]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const [bookId, chapStr, idxStr] = (btn.dataset.jumpBm || "").split(":");
      await openBook(bookId, Number(chapStr), Number(idxStr));
    });
  });

  const libFilter = document.getElementById("lib-filter") as HTMLInputElement | null;
  if (libFilter) {
    libFilter.addEventListener("input", () => {
      state.libraryFilter = libFilter.value;
      render();
      const next = document.getElementById("lib-filter") as HTMLInputElement | null;
      if (next) {
        next.focus();
        next.setSelectionRange(next.value.length, next.value.length);
      }
    });
  }

  document.querySelectorAll<HTMLElement>("[data-open-book]").forEach((btn) => {
    btn.addEventListener("click", () => openBook(btn.dataset.openBook!));
  });

  document.getElementById("btn-continue")?.addEventListener("click", () => {
    if (state.readingState) {
      openBook(
        state.readingState.bookId,
        state.readingState.chapterNumber,
        state.readingState.entryIndex
      );
    }
  });

  document.getElementById("btn-back-lib")?.addEventListener("click", closeBookToLibrary);
  document.getElementById("btn-toggle-toc")?.addEventListener("click", () => {
    state.showTocPane = !state.showTocPane;
    render();
  });

  document.querySelectorAll<HTMLElement>("[data-chap]").forEach((btn) => {
    btn.addEventListener("click", () => loadChapter(Number(btn.dataset.chap)));
  });

  document.querySelectorAll<HTMLElement>("[data-toc-idx]").forEach((btn) => {
    btn.addEventListener("click", () => scrollToEntry(Number(btn.dataset.tocIdx)));
  });

  document.getElementById("btn-layer-moola")?.addEventListener("click", () => {
    state.showMoola = !state.showMoola;
    render();
  });
  document.getElementById("btn-layer-bhashya")?.addEventListener("click", () => {
    state.showBhashya = !state.showBhashya;
    render();
  });
  document.getElementById("btn-layer-teeka")?.addEventListener("click", () => {
    state.showTeeka = !state.showTeeka;
    render();
  });
  document.getElementById("btn-parshve")?.addEventListener("click", () => {
    state.sideBySide = !state.sideBySide;
    render();
  });

  document.querySelectorAll<HTMLElement>("[data-teeka-id]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.activeTeekaId = btn.dataset.teekaId || "";
      render();
    });
  });

  document.getElementById("btn-open-search")?.addEventListener("click", () => {
    state.showSearchModal = true;
    state.showAaPopover = false;
    render();
  });
  document.getElementById("btn-new-win")?.addEventListener("click", () => {
    api.openCrossReferenceWindow(state.activeBook?.id, state.activeChapterNum);
  });
  document.getElementById("btn-print-pdf")?.addEventListener("click", () => {
    window.print();
  });

  document.getElementById("btn-aa")?.addEventListener("click", () => {
    state.showAaPopover = !state.showAaPopover;
    render();
  });

  document.querySelectorAll<HTMLElement>("[data-set-theme]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.theme = btn.dataset.setTheme as ThemeMode;
      render();
    });
  });
  document.getElementById("rng-warmth")?.addEventListener("input", (e) => {
    state.sepiaWarmth = Number((e.target as HTMLInputElement).value);
    applyTypography();
  });
  document.getElementById("rng-fontsize")?.addEventListener("input", (e) => {
    state.fontSize = Number((e.target as HTMLInputElement).value);
    applyTypography();
  });
  document.getElementById("rng-lineheight")?.addEventListener("input", (e) => {
    state.lineHeight = Number((e.target as HTMLInputElement).value);
    applyTypography();
  });

  if (state.showSearchModal) {
    bindSearchModalEvents();
  }
}

function setupKeyboardShortcuts() {
  window.addEventListener("keydown", (e) => {
    const mod = e.metaKey || e.ctrlKey;
    const tag = (e.target as HTMLElement)?.tagName;
    const isInput = tag === "INPUT" || tag === "TEXTAREA";

    if (e.key === "Escape" && (state.showSearchModal || state.showAaPopover)) {
      state.showSearchModal = false;
      state.showAaPopover = false;
      render();
      return;
    }
    if (mod && e.key.toLowerCase() === "f") {
      e.preventDefault();
      state.showSearchModal = true;
      state.showAaPopover = false;
      render();
      return;
    }
    if (mod && e.key.toLowerCase() === "n") {
      e.preventDefault();
      api.openCrossReferenceWindow(state.activeBook?.id, state.activeChapterNum);
      return;
    }
    if (mod && e.key.toLowerCase() === "p") {
      e.preventDefault();
      window.print();
      return;
    }
    if (mod && (e.key === "=" || e.key === "+")) {
      e.preventDefault();
      state.fontSize = Math.min(26, state.fontSize + 1);
      applyTypography();
      return;
    }
    if (mod && e.key === "-") {
      e.preventDefault();
      state.fontSize = Math.max(13, state.fontSize - 1);
      applyTypography();
      return;
    }
    if (mod && e.key === "1") {
      e.preventDefault();
      state.theme = "sepia";
      render();
      return;
    }
    if (mod && e.key === "2") {
      e.preventDefault();
      state.theme = "light";
      render();
      return;
    }
    if (mod && e.key === "3") {
      e.preventDefault();
      state.theme = "dark";
      render();
      return;
    }

    if (!state.activeBook || isInput) return;

    if (mod && e.key.toLowerCase() === "d") {
      e.preventDefault();
      toggleBookmarkForEntry(state.activeEntryIndex);
      return;
    }
    if (mod && e.key.toLowerCase() === "c" && !window.getSelection()?.toString()) {
      e.preventDefault();
      copyEntryWithCitation(state.activeEntryIndex);
      return;
    }
    if ((mod && e.key === "[") || (e.altKey && e.key === "ArrowLeft")) {
      e.preventDefault();
      const idx = state.chapters.findIndex((c) => c.number === state.activeChapterNum);
      if (idx > 0) loadChapter(state.chapters[idx - 1].number);
      return;
    }
    if ((mod && e.key === "]") || (e.altKey && e.key === "ArrowRight")) {
      e.preventDefault();
      const idx = state.chapters.findIndex((c) => c.number === state.activeChapterNum);
      if (idx >= 0 && idx + 1 < state.chapters.length) {
        loadChapter(state.chapters[idx + 1].number);
      }
      return;
    }
    if (e.key === "j" || e.key === "ArrowDown") {
      const max = (state.chapterPayload?.entries.length ?? 1) - 1;
      if (state.activeEntryIndex < max) scrollToEntry(state.activeEntryIndex + 1);
      return;
    }
    if (e.key === "k" || e.key === "ArrowUp") {
      if (state.activeEntryIndex > 0) scrollToEntry(state.activeEntryIndex - 1);
    }
  });
}

async function init() {
  applyTypography();
  setupKeyboardShortcuts();

  const [catalog, bookmarks, readingState] = await Promise.all([
    api.getCatalog(),
    api.getBookmarks(),
    api.getReadingState(),
  ]);

  state.catalog = catalog;
  state.bookmarks = bookmarks;
  state.readingState = readingState;

  const params = new URLSearchParams(window.location.search);
  const bookParam = params.get("book");
  const chapParam = params.get("chapter");
  if (bookParam) {
    await openBook(bookParam, chapParam ? Number(chapParam) : undefined);
    return;
  }

  render();
}

init();
