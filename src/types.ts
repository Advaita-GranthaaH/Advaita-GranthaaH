export interface TeekaOption {
  id: string;
  nameSa: string;
}

export interface BookSummary {
  id: string;
  collection: string;
  category: string;
  titleSa: string;
  titleEn: string;
  authorSa: string;
  proseLabelSa: string;
  teekaNameSa: string;
  teekaOptions: TeekaOption[];
  chapterCount: number;
}

export interface ChapterSummary {
  number: number;
  titleSa: string;
  titleEn: string;
  entryCount: number;
}

export interface TocItem {
  entryIndex: number;
  entryId: string;
  heading: string;
  subSection: string;
  adhikarana: string;
  moolaPreview: string;
}

export interface EntryRecord {
  entryIndex: number;
  entryId: string;
  heading: string;
  subSection: string;
  adhikarana: string;
  moola: string;
  bhashya: string;
  teeka: string;
  teekas: Record<string, string>;
}

export interface ChapterPayload {
  bookId: string;
  chapterNumber: number;
  titleSa: string;
  titleEn: string;
  totalEntries: number;
  offset: number;
  entries: EntryRecord[];
}

export interface SearchHit {
  bookId: string;
  bookTitleSa: string;
  chapterNumber: number;
  entryIndex: number;
  entryId: string;
  heading: string;
  adhikarana: string;
  snippetHtml: string;
}

export interface SearchResponse {
  query: string;
  elapsedMs: number;
  hits: SearchHit[];
}

export interface BookmarkItem {
  bookId: string;
  bookTitleSa: string;
  chapterNumber: number;
  entryIndex: number;
  entryId: string;
  heading: string;
  moolaPreview: string;
  createdAt: string;
}

export interface ReadingState {
  bookId: string;
  chapterNumber: number;
  entryIndex: number;
}
