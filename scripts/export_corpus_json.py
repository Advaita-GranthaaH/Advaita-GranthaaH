#!/usr/bin/env python3
"""
Exports the committed `resources/corpus.sqlite` database back into the JSON
files (`catalog.json` + `<book_id>.json`) expected by the Android offline reader.

Zero external dependencies (Python stdlib only).
Usage:
  python3 scripts/export_corpus_json.py \
    --db resources/corpus.sqlite \
    --out-dir android/app/src/main/assets/advaita_granthaah
"""

import argparse
import json
import sqlite3
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from corpus_text import format_entry  # noqa: E402


def export_corpus(db_path: Path, out_dir: Path) -> tuple[int, int]:
    out_dir.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(str(db_path))
    conn.row_factory = sqlite3.Row

    try:
        books = conn.execute(
            """
            SELECT id, collection, category, title_sa, title_en, author_sa,
                   prose_label_sa, teeka_name_sa, teeka_options_json, chapter_count
            FROM books
            ORDER BY sort_order ASC, id ASC
            """
        ).fetchall()

        catalog = []
        total_entries = 0

        for book in books:
            book_id = book["id"]
            teeka_options = json.loads(book["teeka_options_json"] or "[]")
            teeka_names = [opt["nameSa"] for opt in teeka_options if "nameSa" in opt]
            if not teeka_names and book["teeka_name_sa"]:
                teeka_names = [book["teeka_name_sa"]]

            chapters_rows = conn.execute(
                """
                SELECT number, title_sa, title_en
                FROM chapters
                WHERE book_id = ?
                ORDER BY number ASC
                """,
                (book_id,),
            ).fetchall()

            entries_rows = conn.execute(
                """
                SELECT chapter_number, entry_id, heading, sub_section,
                       adhikarana, moola, bhashya, teeka, teekas_json
                FROM entries
                WHERE book_id = ?
                ORDER BY chapter_number ASC, entry_index ASC
                """,
                (book_id,),
            ).fetchall()

            entries_by_chapter: dict[int, list[dict]] = {}
            for row in entries_rows:
                ch_num = row["chapter_number"]
                teekas = json.loads(row["teekas_json"] or "{}")
                # `teeka` is the first commentary, as the app reads it; the
                # column in the database holds every commentary joined, for search.
                first_teeka = next(iter(teekas.values()), row["teeka"])
                entries_by_chapter.setdefault(ch_num, []).append(
                    format_entry(
                        {
                            "id": row["entry_id"],
                            "heading": row["heading"],
                            "subSection": row["sub_section"],
                            "adhikarana": row["adhikarana"],
                            "moola": row["moola"],
                            "bhashya": row["bhashya"],
                            "teeka": first_teeka,
                            "teekas": teekas,
                        }
                    )
                )
                total_entries += 1

            chapters = []
            for ch in chapters_rows:
                ch_num = ch["number"]
                chapters.append(
                    {
                        "number": ch_num,
                        "titleSa": ch["title_sa"],
                        "titleEn": ch["title_en"],
                        "entries": entries_by_chapter.get(ch_num, []),
                    }
                )

            book_payload = {
                "id": book_id,
                "collection": book["collection"],
                "category": book["category"],
                "titleSa": book["title_sa"],
                "titleEn": book["title_en"],
                "authorSa": book["author_sa"],
                "proseLabelSa": book["prose_label_sa"],
                "teekaNameSa": book["teeka_name_sa"],
                "teekaOptions": teeka_options,
            }
            if book_id == "vishnu_sahasranama":
                book_payload["chapterUnitSa"] = "विभागः"
                book_payload["chapterUnitPluralSa"] = "विभागाः"
            book_payload["chapters"] = chapters
            catalog_entry = {
                "id": book_id,
                "collection": book["collection"],
                "category": book["category"],
                "titleSa": book["title_sa"],
                "titleEn": book["title_en"],
                "authorSa": book["author_sa"],
                "teekaNameSa": book["teeka_name_sa"],
                "teekaNames": teeka_names,
                "chapterCount": book["chapter_count"],
            }
            if book_id == "vishnu_sahasranama":
                catalog_entry["chapterUnitSa"] = "विभागः"
                catalog_entry["chapterUnitPluralSa"] = "विभागाः"
            catalog_entry["file"] = f"{book_id}.json"

            filename = f"{book_id}.json"
            (out_dir / filename).write_text(
                json.dumps(book_payload, ensure_ascii=False, indent=2),
                encoding="utf-8",
            )

            catalog.append(catalog_entry)

        (out_dir / "catalog.json").write_text(
            json.dumps(catalog, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )
        return len(catalog), total_entries
    finally:
        conn.close()


def main() -> None:
    parser = argparse.ArgumentParser(description="Export corpus.sqlite to JSON files")
    parser.add_argument("--db", type=Path, default=Path("resources/corpus.sqlite"))
    parser.add_argument(
        "--out-dir",
        type=Path,
        default=Path("android/app/src/main/assets/advaita_granthaah"),
    )
    args = parser.parse_args()
    books, entries = export_corpus(args.db, args.out_dir)
    print(f"Exported {books} books ({entries} entries) from {args.db} -> {args.out_dir}")


if __name__ == "__main__":
    main()
