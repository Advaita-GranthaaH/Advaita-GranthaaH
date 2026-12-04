mod db;

use db::{
    AppDb, BookSummary, BookmarkItem, ChapterPayload, ChapterSummary, ReadingState, SearchResponse,
    TocItem,
};
use std::path::PathBuf;
use tauri::{path::BaseDirectory, Manager, State, WebviewUrl, WebviewWindowBuilder};

#[tauri::command]
fn get_catalog(db: State<'_, AppDb>) -> Result<Vec<BookSummary>, String> {
    db.get_catalog()
}

#[tauri::command]
fn get_chapters(db: State<'_, AppDb>, book_id: String) -> Result<Vec<ChapterSummary>, String> {
    db.get_chapters(&book_id)
}

#[tauri::command]
fn get_chapter_toc(
    db: State<'_, AppDb>,
    book_id: String,
    chapter_number: i64,
) -> Result<Vec<TocItem>, String> {
    db.get_chapter_toc(&book_id, chapter_number)
}

#[tauri::command]
fn get_chapter_entries(
    db: State<'_, AppDb>,
    book_id: String,
    chapter_number: i64,
    offset: i64,
    limit: i64,
) -> Result<ChapterPayload, String> {
    db.get_chapter_entries(&book_id, chapter_number, offset, limit)
}

#[tauri::command]
fn search_corpus(
    db: State<'_, AppDb>,
    query: String,
    book_id_filter: Option<String>,
    limit: Option<i64>,
) -> Result<SearchResponse, String> {
    db.search_corpus(&query, book_id_filter.as_deref(), limit.unwrap_or(40))
}

#[tauri::command]
fn get_bookmarks(db: State<'_, AppDb>) -> Result<Vec<BookmarkItem>, String> {
    db.get_bookmarks()
}

#[tauri::command]
fn toggle_bookmark(db: State<'_, AppDb>, item: BookmarkItem) -> Result<bool, String> {
    db.toggle_bookmark(item)
}

#[tauri::command]
fn get_reading_state(db: State<'_, AppDb>) -> Result<Option<ReadingState>, String> {
    db.get_reading_state()
}

#[tauri::command]
fn save_reading_state(db: State<'_, AppDb>, state: ReadingState) -> Result<(), String> {
    db.save_reading_state(state)
}

#[tauri::command]
fn open_cross_reference_window(
    app: tauri::AppHandle,
    book_id: Option<String>,
    chapter_number: Option<i64>,
) -> Result<(), String> {
    let millis = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(1);
    let label = format!("xref-{millis}");

    let url_str = match (book_id, chapter_number) {
        (Some(b), Some(c)) => format!("index.html?book={b}&chapter={c}"),
        (Some(b), None) => format!("index.html?book={b}"),
        _ => "index.html".to_string(),
    };

    WebviewWindowBuilder::new(&app, label, WebviewUrl::App(url_str.into()))
        .title("अद्वैतग्रन्थावलिः — Cross-Reference")
        .inner_size(1120.0, 780.0)
        .min_inner_size(820.0, 560.0)
        .build()
        .map_err(|e| format!("Failed to open cross-reference window: {e}"))?;

    Ok(())
}

fn resolve_corpus_path(app: &tauri::App) -> Result<PathBuf, String> {
    if let Ok(p) = app
        .path()
        .resolve("resources/corpus.sqlite", BaseDirectory::Resource)
    {
        if p.exists() {
            return Ok(p);
        }
    }
    let dev_path = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("resources/corpus.sqlite");
    if dev_path.exists() {
        return Ok(dev_path);
    }
    Err("Could not locate resources/corpus.sqlite".to_string())
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .setup(|app| {
            let corpus_path = resolve_corpus_path(app)?;
            let app_data_dir = app
                .path()
                .app_data_dir()
                .map_err(|e| format!("Failed to resolve app_data_dir: {e}"))?;
            let user_db_path = app_data_dir.join("user_data.sqlite");

            let db = AppDb::open(&corpus_path, &user_db_path)?;
            app.manage(db);
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            get_catalog,
            get_chapters,
            get_chapter_toc,
            get_chapter_entries,
            search_corpus,
            get_bookmarks,
            toggle_bookmark,
            get_reading_state,
            save_reading_state,
            open_cross_reference_window,
        ])
        .run(tauri::generate_context!())
        .expect("error while running Advaita Granthavali desktop application");
}
