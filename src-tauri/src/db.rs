use rusqlite::{params, Connection, OpenFlags};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::path::Path;
use std::sync::Mutex;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TeekaOption {
    pub id: String,
    pub name_sa: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BookSummary {
    pub id: String,
    pub collection: String,
    pub category: String,
    pub title_sa: String,
    pub title_en: String,
    pub author_sa: String,
    pub prose_label_sa: String,
    pub teeka_name_sa: String,
    pub teeka_options: Vec<TeekaOption>,
    pub chapter_count: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ChapterSummary {
    pub number: i64,
    pub title_sa: String,
    pub title_en: String,
    pub entry_count: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TocItem {
    pub entry_index: i64,
    pub entry_id: String,
    pub heading: String,
    pub sub_section: String,
    pub adhikarana: String,
    pub moola_preview: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct EntryRecord {
    pub entry_index: i64,
    pub entry_id: String,
    pub heading: String,
    pub sub_section: String,
    pub adhikarana: String,
    pub moola: String,
    pub bhashya: String,
    pub teeka: String,
    pub teekas: HashMap<String, String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ChapterPayload {
    pub book_id: String,
    pub chapter_number: i64,
    pub title_sa: String,
    pub title_en: String,
    pub total_entries: i64,
    pub offset: i64,
    pub entries: Vec<EntryRecord>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SearchHit {
    pub book_id: String,
    pub book_title_sa: String,
    pub chapter_number: i64,
    pub entry_index: i64,
    pub entry_id: String,
    pub heading: String,
    pub adhikarana: String,
    pub snippet_html: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SearchResponse {
    pub query: String,
    pub elapsed_ms: f64,
    pub hits: Vec<SearchHit>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BookmarkItem {
    pub book_id: String,
    pub book_title_sa: String,
    pub chapter_number: i64,
    pub entry_index: i64,
    pub entry_id: String,
    pub heading: String,
    pub moola_preview: String,
    pub created_at: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ReadingState {
    pub book_id: String,
    pub chapter_number: i64,
    pub entry_index: i64,
}

pub struct AppDb {
    pub corpus: Mutex<Connection>,
    pub user: Mutex<Connection>,
}

impl AppDb {
    pub fn open(corpus_path: &Path, user_db_path: &Path) -> Result<Self, String> {
        let corpus = Connection::open_with_flags(
            corpus_path,
            OpenFlags::SQLITE_OPEN_READ_ONLY | OpenFlags::SQLITE_OPEN_NO_MUTEX,
        )
        .map_err(|e| format!("Failed to open corpus DB at {}: {e}", corpus_path.display()))?;
        let _ = corpus.execute_batch("PRAGMA cache_size = -2000; PRAGMA mmap_size = 0;");

        if let Some(parent) = user_db_path.parent() {
            std::fs::create_dir_all(parent)
                .map_err(|e| format!("Failed to create app data dir: {e}"))?;
        }
        let user = Connection::open(user_db_path)
            .map_err(|e| format!("Failed to open user DB at {}: {e}", user_db_path.display()))?;

        user.execute_batch(
            "
            CREATE TABLE IF NOT EXISTS bookmarks (
                book_id TEXT NOT NULL,
                chapter_number INTEGER NOT NULL,
                entry_index INTEGER NOT NULL,
                entry_id TEXT NOT NULL,
                book_title_sa TEXT NOT NULL,
                heading TEXT NOT NULL,
                moola_preview TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (datetime('now')),
                PRIMARY KEY (book_id, chapter_number, entry_index)
            );
            CREATE TABLE IF NOT EXISTS reading_state (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                book_id TEXT NOT NULL,
                chapter_number INTEGER NOT NULL,
                entry_index INTEGER NOT NULL,
                updated_at TEXT NOT NULL DEFAULT (datetime('now'))
            );
            ",
        )
        .map_err(|e| format!("Failed to initialize user DB schema: {e}"))?;

        Ok(Self {
            corpus: Mutex::new(corpus),
            user: Mutex::new(user),
        })
    }

    pub fn get_catalog(&self) -> Result<Vec<BookSummary>, String> {
        let conn = self.corpus.lock().map_err(|e| e.to_string())?;
        let mut stmt = conn
            .prepare(
                "SELECT id, collection, category, title_sa, title_en, author_sa,
                        prose_label_sa, teeka_name_sa, teeka_options_json, chapter_count
                 FROM books ORDER BY sort_order ASC, title_en ASC",
            )
            .map_err(|e| e.to_string())?;

        let rows = stmt
            .query_map([], |row| {
                let teeka_json: String = row.get(8)?;
                let teeka_options: Vec<TeekaOption> =
                    serde_json::from_str(&teeka_json).unwrap_or_default();
                Ok(BookSummary {
                    id: row.get(0)?,
                    collection: row.get(1)?,
                    category: row.get(2)?,
                    title_sa: row.get(3)?,
                    title_en: row.get(4)?,
                    author_sa: row.get(5)?,
                    prose_label_sa: row.get(6)?,
                    teeka_name_sa: row.get(7)?,
                    teeka_options,
                    chapter_count: row.get(9)?,
                })
            })
            .map_err(|e| e.to_string())?;

        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| e.to_string())
    }

    pub fn get_chapters(&self, book_id: &str) -> Result<Vec<ChapterSummary>, String> {
        let conn = self.corpus.lock().map_err(|e| e.to_string())?;
        let mut stmt = conn
            .prepare(
                "SELECT number, title_sa, title_en, entry_count
                 FROM chapters WHERE book_id = ?1 ORDER BY number ASC",
            )
            .map_err(|e| e.to_string())?;

        let rows = stmt
            .query_map([book_id], |row| {
                Ok(ChapterSummary {
                    number: row.get(0)?,
                    title_sa: row.get(1)?,
                    title_en: row.get(2)?,
                    entry_count: row.get(3)?,
                })
            })
            .map_err(|e| e.to_string())?;

        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| e.to_string())
    }

    pub fn get_chapter_toc(
        &self,
        book_id: &str,
        chapter_number: i64,
    ) -> Result<Vec<TocItem>, String> {
        let conn = self.corpus.lock().map_err(|e| e.to_string())?;
        let mut stmt = conn
            .prepare(
                "SELECT entry_index, entry_id, heading, sub_section, adhikarana, substr(moola, 1, 90)
                 FROM entries
                 WHERE book_id = ?1 AND chapter_number = ?2
                 ORDER BY entry_index ASC",
            )
            .map_err(|e| e.to_string())?;

        let rows = stmt
            .query_map(params![book_id, chapter_number], |row| {
                let preview: String = row.get(5)?;
                Ok(TocItem {
                    entry_index: row.get(0)?,
                    entry_id: row.get(1)?,
                    heading: row.get(2)?,
                    sub_section: row.get(3)?,
                    adhikarana: row.get(4)?,
                    moola_preview: preview.replace('\n', " "),
                })
            })
            .map_err(|e| e.to_string())?;

        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| e.to_string())
    }

    pub fn get_chapter_entries(
        &self,
        book_id: &str,
        chapter_number: i64,
        offset: i64,
        limit: i64,
    ) -> Result<ChapterPayload, String> {
        let conn = self.corpus.lock().map_err(|e| e.to_string())?;

        let (title_sa, title_en, total_entries): (String, String, i64) = conn
            .query_row(
                "SELECT title_sa, title_en, entry_count FROM chapters
                 WHERE book_id = ?1 AND number = ?2",
                params![book_id, chapter_number],
                |row| Ok((row.get(0)?, row.get(1)?, row.get(2)?)),
            )
            .map_err(|e| format!("Chapter not found ({book_id} #{chapter_number}): {e}"))?;

        let safe_limit = limit.clamp(1, 200);
        let safe_offset = offset.max(0);

        let mut stmt = conn
            .prepare(
                "SELECT entry_index, entry_id, heading, sub_section, adhikarana,
                        moola, bhashya, teeka, teekas_json
                 FROM entries
                 WHERE book_id = ?1 AND chapter_number = ?2
                 ORDER BY entry_index ASC
                 LIMIT ?3 OFFSET ?4",
            )
            .map_err(|e| e.to_string())?;

        let rows = stmt
            .query_map(
                params![book_id, chapter_number, safe_limit, safe_offset],
                |row| {
                    let teekas_str: String = row.get(8)?;
                    let teekas: HashMap<String, String> =
                        serde_json::from_str(&teekas_str).unwrap_or_default();
                    Ok(EntryRecord {
                        entry_index: row.get(0)?,
                        entry_id: row.get(1)?,
                        heading: row.get(2)?,
                        sub_section: row.get(3)?,
                        adhikarana: row.get(4)?,
                        moola: row.get(5)?,
                        bhashya: row.get(6)?,
                        teeka: row.get(7)?,
                        teekas,
                    })
                },
            )
            .map_err(|e| e.to_string())?;

        let entries = rows
            .collect::<Result<Vec<_>, _>>()
            .map_err(|e| e.to_string())?;

        Ok(ChapterPayload {
            book_id: book_id.to_string(),
            chapter_number,
            title_sa,
            title_en,
            total_entries,
            offset: safe_offset,
            entries,
        })
    }

    pub fn search_corpus(
        &self,
        raw_query: &str,
        book_id_filter: Option<&str>,
        limit: i64,
    ) -> Result<SearchResponse, String> {
        let start = std::time::Instant::now();
        let fts_query = build_fts_query(raw_query);
        if fts_query.is_empty() {
            return Ok(SearchResponse {
                query: raw_query.to_string(),
                elapsed_ms: 0.0,
                hits: Vec::new(),
            });
        }

        let conn = self.corpus.lock().map_err(|e| e.to_string())?;
        let safe_limit = limit.clamp(1, 100);

        let sql = if book_id_filter.is_some() {
            "SELECT f.book_id, b.title_sa, f.chapter_number, f.entry_index, f.entry_id,
                    f.heading, f.adhikarana,
                    COALESCE(
                        NULLIF(snippet(entries_fts, 6, '<mark>', '</mark>', '…', 14), ''),
                        NULLIF(snippet(entries_fts, 7, '<mark>', '</mark>', '…', 14), ''),
                        snippet(entries_fts, 8, '<mark>', '</mark>', '…', 14)
                    ) AS snip
             FROM entries_fts f
             JOIN books b ON b.id = f.book_id
             WHERE entries_fts MATCH ?1 AND f.book_id = ?2
             ORDER BY bm25(entries_fts, 0.0, 0.0, 0.0, 0.0, 2.0, 2.0, 5.0, 2.0, 1.0)
             LIMIT ?3"
        } else {
            "SELECT f.book_id, b.title_sa, f.chapter_number, f.entry_index, f.entry_id,
                    f.heading, f.adhikarana,
                    COALESCE(
                        NULLIF(snippet(entries_fts, 6, '<mark>', '</mark>', '…', 14), ''),
                        NULLIF(snippet(entries_fts, 7, '<mark>', '</mark>', '…', 14), ''),
                        snippet(entries_fts, 8, '<mark>', '</mark>', '…', 14)
                    ) AS snip
             FROM entries_fts f
             JOIN books b ON b.id = f.book_id
             WHERE entries_fts MATCH ?1
             ORDER BY bm25(entries_fts, 0.0, 0.0, 0.0, 0.0, 2.0, 2.0, 5.0, 2.0, 1.0)
             LIMIT ?2"
        };

        let mut stmt = conn.prepare(sql).map_err(|e| e.to_string())?;
        let map_row = |row: &rusqlite::Row<'_>| -> rusqlite::Result<SearchHit> {
            Ok(SearchHit {
                book_id: row.get(0)?,
                book_title_sa: row.get(1)?,
                chapter_number: row.get(2)?,
                entry_index: row.get(3)?,
                entry_id: row.get(4)?,
                heading: row.get(5)?,
                adhikarana: row.get(6)?,
                snippet_html: row.get::<_, Option<String>>(7)?.unwrap_or_default(),
            })
        };

        let hits = if let Some(bid) = book_id_filter {
            stmt.query_map(params![fts_query, bid, safe_limit], map_row)
                .map_err(|e| e.to_string())?
                .collect::<Result<Vec<_>, _>>()
                .map_err(|e| e.to_string())?
        } else {
            stmt.query_map(params![fts_query, safe_limit], map_row)
                .map_err(|e| e.to_string())?
                .collect::<Result<Vec<_>, _>>()
                .map_err(|e| e.to_string())?
        };

        let elapsed_ms = start.elapsed().as_secs_f64() * 1000.0;
        Ok(SearchResponse {
            query: raw_query.to_string(),
            elapsed_ms,
            hits,
        })
    }

    pub fn get_bookmarks(&self) -> Result<Vec<BookmarkItem>, String> {
        let conn = self.user.lock().map_err(|e| e.to_string())?;
        let mut stmt = conn
            .prepare(
                "SELECT book_id, book_title_sa, chapter_number, entry_index, entry_id,
                        heading, moola_preview, created_at
                 FROM bookmarks ORDER BY created_at DESC",
            )
            .map_err(|e| e.to_string())?;

        let rows = stmt
            .query_map([], |row| {
                Ok(BookmarkItem {
                    book_id: row.get(0)?,
                    book_title_sa: row.get(1)?,
                    chapter_number: row.get(2)?,
                    entry_index: row.get(3)?,
                    entry_id: row.get(4)?,
                    heading: row.get(5)?,
                    moola_preview: row.get(6)?,
                    created_at: row.get(7)?,
                })
            })
            .map_err(|e| e.to_string())?;

        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| e.to_string())
    }

    pub fn toggle_bookmark(&self, item: BookmarkItem) -> Result<bool, String> {
        let conn = self.user.lock().map_err(|e| e.to_string())?;
        let exists: bool = conn
            .query_row(
                "SELECT EXISTS(SELECT 1 FROM bookmarks WHERE book_id = ?1 AND chapter_number = ?2 AND entry_index = ?3)",
                params![item.book_id, item.chapter_number, item.entry_index],
                |row| row.get(0),
            )
            .map_err(|e| e.to_string())?;

        if exists {
            conn.execute(
                "DELETE FROM bookmarks WHERE book_id = ?1 AND chapter_number = ?2 AND entry_index = ?3",
                params![item.book_id, item.chapter_number, item.entry_index],
            )
            .map_err(|e| e.to_string())?;
            Ok(false)
        } else {
            conn.execute(
                "INSERT INTO bookmarks (book_id, book_title_sa, chapter_number, entry_index, entry_id, heading, moola_preview)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
                params![
                    item.book_id,
                    item.book_title_sa,
                    item.chapter_number,
                    item.entry_index,
                    item.entry_id,
                    item.heading,
                    item.moola_preview
                ],
            )
            .map_err(|e| e.to_string())?;
            Ok(true)
        }
    }

    pub fn get_reading_state(&self) -> Result<Option<ReadingState>, String> {
        let conn = self.user.lock().map_err(|e| e.to_string())?;
        let mut stmt = conn
            .prepare("SELECT book_id, chapter_number, entry_index FROM reading_state WHERE id = 1")
            .map_err(|e| e.to_string())?;
        let mut rows = stmt
            .query_map([], |row| {
                Ok(ReadingState {
                    book_id: row.get(0)?,
                    chapter_number: row.get(1)?,
                    entry_index: row.get(2)?,
                })
            })
            .map_err(|e| e.to_string())?;

        match rows.next() {
            Some(Ok(s)) => Ok(Some(s)),
            Some(Err(e)) => Err(e.to_string()),
            None => Ok(None),
        }
    }

    pub fn save_reading_state(&self, state: ReadingState) -> Result<(), String> {
        let conn = self.user.lock().map_err(|e| e.to_string())?;
        conn.execute(
            "INSERT INTO reading_state (id, book_id, chapter_number, entry_index, updated_at)
             VALUES (1, ?1, ?2, ?3, datetime('now'))
             ON CONFLICT(id) DO UPDATE SET
               book_id = excluded.book_id,
               chapter_number = excluded.chapter_number,
               entry_index = excluded.entry_index,
               updated_at = datetime('now')",
            params![state.book_id, state.chapter_number, state.entry_index],
        )
        .map_err(|e| e.to_string())?;
        Ok(())
    }
}

/// Converts user search text into a safe FTS5 prefix query, stripping FTS syntax punctuation.
pub fn build_fts_query(raw: &str) -> String {
    let tokens: Vec<String> = raw
        .split_whitespace()
        .filter_map(|tok| {
            let cleaned: String = tok
                .chars()
                .filter(|c| {
                    c.is_alphanumeric() || ('\u{0900}'..='\u{097F}').contains(c)
                })
                .collect();
            if cleaned.is_empty() {
                None
            } else {
                Some(format!("\"{cleaned}\"*"))
            }
        })
        .collect();
    tokens.join(" AND ")
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::PathBuf;

    fn test_db() -> AppDb {
        let corpus = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("resources/corpus.sqlite");
        let tmp_user = std::env::temp_dir().join("advaita_test_user.sqlite");
        let _ = std::fs::remove_file(&tmp_user);
        AppDb::open(&corpus, &tmp_user).expect("open test db")
    }

    #[test]
    fn test_catalog_and_chapter_streaming() {
        let db = test_db();
        let books = db.get_catalog().expect("catalog");
        assert!(books.iter().any(|b| b.id == "brahmasutra"));
        let chaps = db.get_chapters("brahmasutra").expect("chapters");
        assert_eq!(chaps.len(), 4);
        let payload = db.get_chapter_entries("brahmasutra", 1, 0, 50).expect("entries");
        assert!(!payload.entries.is_empty());
        assert!(payload.entries[0].teekas.contains_key("RP"));
    }

    #[test]
    fn test_fts5_devanagari_search() {
        let db = test_db();
        let res = db.search_corpus("ब्रह्मजिज्ञासा", None, 20).expect("search");
        assert!(!res.hits.is_empty());
        assert!(res.elapsed_ms < 100.0, "Search took {} ms", res.elapsed_ms);
        assert!(res.hits[0].snippet_html.contains("<mark>"));
    }

    #[test]
    fn test_bookmarks_roundtrip() {
        let db = test_db();
        let item = BookmarkItem {
            book_id: "brahmasutra".into(),
            book_title_sa: "ब्रह्मसूत्राणि".into(),
            chapter_number: 1,
            entry_index: 0,
            entry_id: "1.1".into(),
            heading: "प्रथमः पादः • सूत्रम् १".into(),
            moola_preview: "अथातो ब्रह्मजिज्ञासा ॥ १ ॥".into(),
            created_at: String::new(),
        };
        assert!(db.toggle_bookmark(item.clone()).expect("add"));
        assert_eq!(db.get_bookmarks().expect("list").len(), 1);
        assert!(!db.toggle_bookmark(item).expect("remove"));
        assert_eq!(db.get_bookmarks().expect("list").len(), 0);
    }
}
