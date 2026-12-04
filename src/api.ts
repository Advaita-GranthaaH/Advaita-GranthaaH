import { invoke } from "@tauri-apps/api/core";
import type {
  BookSummary,
  BookmarkItem,
  ChapterPayload,
  ChapterSummary,
  ReadingState,
  SearchResponse,
  TocItem,
} from "./types";

export const api = {
  getCatalog: () => invoke<BookSummary[]>("get_catalog"),
  getChapters: (bookId: string) =>
    invoke<ChapterSummary[]>("get_chapters", { bookId }),
  getChapterToc: (bookId: string, chapterNumber: number) =>
    invoke<TocItem[]>("get_chapter_toc", { bookId, chapterNumber }),
  getChapterEntries: (
    bookId: string,
    chapterNumber: number,
    offset = 0,
    limit = 200
  ) =>
    invoke<ChapterPayload>("get_chapter_entries", {
      bookId,
      chapterNumber,
      offset,
      limit,
    }),
  searchCorpus: (query: string, bookIdFilter?: string | null, limit = 40) =>
    invoke<SearchResponse>("search_corpus", {
      query,
      bookIdFilter: bookIdFilter ?? null,
      limit,
    }),
  getBookmarks: () => invoke<BookmarkItem[]>("get_bookmarks"),
  toggleBookmark: (item: BookmarkItem) =>
    invoke<boolean>("toggle_bookmark", { item }),
  getReadingState: () => invoke<ReadingState | null>("get_reading_state"),
  saveReadingState: (state: ReadingState) =>
    invoke<void>("save_reading_state", { state }),
  openCrossReferenceWindow: (bookId?: string, chapterNumber?: number) =>
    invoke<void>("open_cross_reference_window", {
      bookId: bookId ?? null,
      chapterNumber: chapterNumber ?? null,
    }),
};
