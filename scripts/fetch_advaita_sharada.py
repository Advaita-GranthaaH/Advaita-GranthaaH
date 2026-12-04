#!/usr/bin/env python3
"""
Fetches the Prasthana Trayi corpus (10 Upanishads, Brahma Sutras, Bhagavad Gita)
with Moola Mantra/Shloka/Sutra, Sri Shankara Bhashya, and Anandagiri Teeka
(plus Ratnaprabha for Brahma Sutras) from https://advaitasharada.sringeri.net/
and writes structured JSON files into app/src/main/assets/prasthana_trayi/
for 100% offline reading in the Android APK.
"""

import json
import os
import re
import time

import requests
from bs4 import BeautifulSoup, NavigableString, Tag

BASE_URL = "https://advaitasharada.sringeri.net"
OUT_DIR = os.path.join("app", "src", "main", "assets", "prasthana_trayi")

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept-Language": "sa,en-US;q=0.9,en;q=0.8",
}

TEXTS = [
    # --- Shruti Prasthanam (10 Principal Upanishads) ---
    {
        "id": "isha",
        "category": "upanishad",
        "titleSa": "ईशावास्योपनिषत्",
        "titleEn": "Isha Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "isha-bhashya",
        "teekaOptions": [{"id": "AIS", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "kena_pada",
        "category": "upanishad",
        "titleSa": "केनोपनिषत् (पदभाष्यम्)",
        "titleEn": "Kena Upanishad (Pada Bhashya)",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kena-pada-bhashya",
        "teekaOptions": [{"id": "AKP", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "kena_vakya",
        "category": "upanishad",
        "titleSa": "केनोपनिषत् (वाक्यभाष्यम्)",
        "titleEn": "Kena Upanishad (Vakya Bhashya)",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kena-vakya-bhashya",
        "teekaOptions": [{"id": "AKV", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "katha",
        "category": "upanishad",
        "titleSa": "कठोपनिषत्",
        "titleEn": "Katha Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kathaka-bhashya",
        "teekaOptions": [{"id": "AK", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "prashna",
        "category": "upanishad",
        "titleSa": "प्रश्नोपनिषत्",
        "titleEn": "Prashna Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "prashna-bhashya",
        "teekaOptions": [{"id": "AP", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "mundaka",
        "category": "upanishad",
        "titleSa": "मुण्डकोपनिषत्",
        "titleEn": "Mundaka Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "mundaka-bhashya",
        "teekaOptions": [{"id": "AM", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "mandukya",
        "category": "upanishad",
        "titleSa": "माण्डूक्योपनिषत्",
        "titleEn": "Mandukya Upanishad & Karika",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "mandukya-karika-bhashya",
        "teekaOptions": [{"id": "AY", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः / कारिका",
    },
    {
        "id": "taittiriya",
        "category": "upanishad",
        "titleSa": "तैत्तिरीयोपनिषत्",
        "titleEn": "Taittiriya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "taittiriya-bhashya",
        "teekaOptions": [{"id": "AT", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "अनुवाकः",
    },
    {
        "id": "aitareya",
        "category": "upanishad",
        "titleSa": "ऐतरेयोपनिषत्",
        "titleEn": "Aitareya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "aitareya-bhashya",
        "teekaOptions": [{"id": "AA", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "chandogya",
        "category": "upanishad",
        "titleSa": "छान्दोग्योपनिषत्",
        "titleEn": "Chandogya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "chandogya-bhashya",
        "teekaOptions": [{"id": "AC", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "brihadaranyaka",
        "category": "upanishad",
        "titleSa": "बृहदारण्यकोपनिषत्",
        "titleEn": "Brihadaranyaka Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "brihadaranyaka-bhashya",
        "teekaOptions": [{"id": "AB", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    # --- Nyaya Prasthanam (Brahma Sutras) ---
    {
        "id": "brahmasutra",
        "category": "brahmasutra",
        "titleSa": "ब्रह्मसूत्राणि",
        "titleEn": "Brahma Sutras",
        "teekaNameSa": "न्यायनिर्णयः / रत्नप्रभा",
        "work": "brahmasutra-bhashya",
        "teekaOptions": [
            {"id": "NY", "nameSa": "न्यायनिर्णयः (आनन्दगिरिः)"},
            {"id": "RP", "nameSa": "रत्नप्रभा"},
        ],
        "entryLabel": "सूत्रम्",
        "mergeSplitChapters": True,
    },
    # --- Smriti Prasthanam (Bhagavad Gita) ---
    {
        "id": "gita",
        "category": "gita",
        "titleSa": "श्रीमद्भगवद्गीता",
        "titleEn": "Srimad Bhagavad Gita",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "bhagavadgita-bhashya",
        "teekaOptions": [{"id": "AG", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "श्लोकः",
    },
]


def fetch_url(session: requests.Session, url: str, retries: int = 3) -> str | None:
    for attempt in range(retries):
        try:
            resp = session.get(url, headers=HEADERS, timeout=30)
            if resp.status_code == 200:
                resp.encoding = "utf-8"
                return resp.text
            if resp.status_code == 404:
                return None
            print(f"  [WARN] HTTP {resp.status_code} for {url}")
        except requests.RequestException as exc:
            print(f"  [WARN] Attempt {attempt + 1} failed for {url}: {exc}")
        time.sleep(0.8 + attempt)
    return None


def fetch_json(session: requests.Session, url: str, retries: int = 3) -> dict | None:
    for attempt in range(retries):
        try:
            resp = session.get(url, headers=HEADERS, timeout=30)
            if resp.status_code == 200:
                resp.encoding = "utf-8"
                return resp.json()
            if resp.status_code == 404:
                return None
            print(f"  [WARN] HTTP {resp.status_code} for {url}")
        except (requests.RequestException, ValueError) as exc:
            print(f"  [WARN] Attempt {attempt + 1} failed for {url}: {exc}")
        time.sleep(0.8 + attempt)
    return None


def clean_text(text: str) -> str:
    if not text:
        return ""
    text = text.replace("\u00ad", "").replace("\u200b", "")
    lines = [re.sub(r"[ \t]+", " ", line).strip() for line in text.splitlines()]
    return "\n".join(line for line in lines if line)


def extract_html_text(el: Tag | str, preserve_breaks: bool = True) -> str:
    soup = BeautifulSoup(el, "lxml") if isinstance(el, str) else el
    if preserve_breaks:
        for br in soup.find_all("br"):
            br.replace_with(NavigableString("\n"))
    return clean_text(soup.get_text(" " if not preserve_breaks else ""))


def discover_chunks(session: requests.Session, work: str) -> list[tuple[str, str]]:
    """Fetches chunk 1 of a work and extracts all (chunk_slug, title_sa) from the sidebar TOC."""
    first_url = f"{BASE_URL}/read/{work}/1"
    html = fetch_url(session, first_url)
    if not html:
        return []
    soup = BeautifulSoup(html, "lxml")
    chunks: list[tuple[str, str]] = []
    seen = set()
    prefix = f"/read/{work}/"
    for a in soup.select(f'.side ol a[href^="{prefix}"]'):
        href = a.get("href", "").split("#")[0].split("?")[0]
        slug = href[len(prefix):].strip("/")
        if slug and slug not in seen:
            seen.add(slug)
            title = clean_text(a.get_text(" ", strip=True))
            chunks.append((slug, title))
    if not chunks:
        chunks.append(("1", "प्रथमः विभागः"))
    return chunks


def extract_sidebar_metadata(soup: BeautifulSoup) -> tuple[dict[str, str], dict[str, str]]:
    """
    Extracts anchor metadata from .side:
    - section_map: unit_id -> section name (e.g. प्रथमः पादः, प्रथमा वल्ली)
    - adhikarana_map: unit_id -> adhikarana name (e.g. जिज्ञासाधिकरणम्)
    """
    section_map: dict[str, str] = {}
    adhikarana_map: dict[str, str] = {}
    for a in soup.select('.side a[href^="#"]'):
        target_id = a.get("href", "").lstrip("#").strip()
        label = clean_text(a.get_text(" ", strip=True))
        if not target_id or not label:
            continue
        if "धिकरण" in label:
            adhikarana_map[target_id] = label
        elif not re.fullmatch(r"[०-९0-9.\-]+", label):
            # Non-numeric anchor label (e.g. प्रथमः पादः, प्रथमा वल्ली, प्रथमोऽनुवाकः)
            section_map[target_id] = label
    return section_map, adhikarana_map


def parse_chunk_entries(
    html: str,
    vy_maps: dict[str, dict],
    primary_vy_id: str,
    chapter_num: int,
    fallback_title: str,
    entry_label: str,
    start_idx: int = 1,
) -> tuple[str, list[dict], int]:
    soup = BeautifulSoup(html, "lxml")
    main = soup.select_one("main.text") or soup.select_one("main") or soup.body

    head_el = main.select_one(".chapter-head")
    chapter_title = clean_text(head_el.get_text(" ", strip=True)) if head_el else fallback_title
    if not chapter_title:
        chapter_title = fallback_title
    # Clean split-chapter suffix like "तृतीयोऽध्यायः (१)" -> "तृतीयोऽध्यायः"
    chapter_title = re.sub(r"\s*\([०-९0-9]+\)\s*$", "", chapter_title).strip()

    section_map, adhikarana_map = extract_sidebar_metadata(soup)

    entries = []
    idx = start_idx
    sub_heading = ""
    current_adhikarana = ""

    def new_cur(heading: str) -> dict:
        return {
            "heading": heading,
            "subSection": sub_heading,
            "adhikarana": "",
            "moola": [],
            "bhashya": [],
            "teekas": {vy_id: [] for vy_id in vy_maps},
        }

    cur = new_cur("उपोद्घातः")

    def append_teeka_for(unit_id: str | None):
        if not unit_id:
            return
        for vy_id, vy_map in vy_maps.items():
            if unit_id in vy_map:
                for item in vy_map[unit_id]:
                    raw_html = item.get("html", "")
                    txt = extract_html_text(raw_html, preserve_breaks=True)
                    if txt:
                        cur["teekas"][vy_id].append(txt)

    def has_content(c: dict) -> bool:
        return bool(c["moola"] or c["bhashya"] or any(c["teekas"].values()))

    def flush():
        nonlocal idx, cur
        if has_content(cur):
            teekas_joined = {
                vy_id: "\n\n".join(parts).strip()
                for vy_id, parts in cur["teekas"].items()
                if parts
            }
            primary_teeka = teekas_joined.get(primary_vy_id, "")
            if not primary_teeka and teekas_joined:
                primary_teeka = next(iter(teekas_joined.values()))
            entries.append(
                {
                    "id": f"{chapter_num}.{idx}",
                    "heading": cur["heading"],
                    "subSection": cur["subSection"],
                    "adhikarana": cur["adhikarana"],
                    "moola": "\n\n".join(cur["moola"]).strip(),
                    "bhashya": "\n\n".join(cur["bhashya"]).strip(),
                    "teeka": primary_teeka,
                    "teekas": teekas_joined,
                }
            )
            idx += 1
            cur = new_cur(f"{entry_label} {idx}")

    for unit in main.select(".unit"):
        classes = set(unit.get("class", []))
        unit_id = unit.get("id", "")

        if "kind-heading" in classes:
            heading_txt = extract_html_text(unit, preserve_breaks=False) or section_map.get(unit_id, "")
            if heading_txt:
                if has_content(cur):
                    flush()
                sub_heading = heading_txt
                cur["subSection"] = sub_heading
                cur["heading"] = heading_txt
            append_teeka_for(unit_id)
            continue

        if "verse" in classes:
            if has_content(cur):
                flush()

            verse_text_el = unit.select_one(".verse-text")
            verse_no_el = unit.select_one(".verse-no")
            moola_txt = extract_html_text(verse_text_el or unit, preserve_breaks=True)
            v_no = clean_text(verse_no_el.get_text(" ", strip=True)) if verse_no_el else ""

            adh = adhikarana_map.get(unit_id, "")
            if adh:
                current_adhikarana = adh
                cur["adhikarana"] = adh
            elif current_adhikarana:
                # Keep tracking current adhikarana for navigation context if needed,
                # but only mark the starting verse with the adhikarana badge
                pass

            base_h = f"{entry_label} {v_no}" if v_no else f"{entry_label} {idx}"
            cur["subSection"] = sub_heading
            cur["heading"] = f"{sub_heading} • {base_h}" if sub_heading else base_h

            if moola_txt:
                cur["moola"].append(moola_txt)
            append_teeka_for(unit_id)
            continue

        # Prose / Bhashya / Avatarika / Colophon
        prose_txt = extract_html_text(unit, preserve_breaks=True)
        if prose_txt:
            cur["bhashya"].append(prose_txt)
        append_teeka_for(unit_id)

    flush()
    return chapter_title, entries, idx


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    session = requests.Session()
    catalog = []

    for item in TEXTS:
        work = item["work"]
        teeka_opts = item["teekaOptions"]
        primary_vy_id = teeka_opts[0]["id"]
        merge_split = item.get("mergeSplitChapters", False)
        chunks = discover_chunks(session, work)
        print(f"\nFetching {item['titleEn']} (work={work}, teekas={[t['id'] for t in teeka_opts]}, chunks={len(chunks)})...")

        # Group chunks by logical chapter number (e.g. "3-1" and "3-2" -> chapter 3)
        grouped_chunks: list[tuple[int, list[tuple[str, str]]]] = []
        if merge_split:
            by_chap: dict[int, list[tuple[str, str]]] = {}
            for slug, title in chunks:
                m = re.match(r"^(\d+)", slug)
                c_num = int(m.group(1)) if m else len(by_chap) + 1
                by_chap.setdefault(c_num, []).append((slug, title))
            for c_num in sorted(by_chap):
                grouped_chunks.append((c_num, by_chap[c_num]))
        else:
            for idx, ch_pair in enumerate(chunks, start=1):
                grouped_chunks.append((idx, [ch_pair]))

        chapters = []
        for chap_num, chunk_list in grouped_chunks:
            merged_entries = []
            chap_title = ""
            next_idx = 1

            for chunk_slug, chunk_title in chunk_list:
                page_url = f"{BASE_URL}/read/{work}/{chunk_slug}"
                html = fetch_url(session, page_url)
                vy_maps = {}
                for opt in teeka_opts:
                    vy_id = opt["id"]
                    vy_url = f"{BASE_URL}/vyakhya/{work}/{chunk_slug}.{vy_id}.json"
                    vy_maps[vy_id] = fetch_json(session, vy_url) or {}

                if html:
                    parsed_title, chunk_entries, next_idx = parse_chunk_entries(
                        html=html,
                        vy_maps=vy_maps,
                        primary_vy_id=primary_vy_id,
                        chapter_num=chap_num,
                        fallback_title=chunk_title or f"अध्यायः {chap_num}",
                        entry_label=item["entryLabel"],
                        start_idx=next_idx,
                    )
                    if not chap_title:
                        chap_title = parsed_title
                    merged_entries.extend(chunk_entries)
                    print(f"  Chunk {chunk_slug} -> Ch.{chap_num}: +{len(chunk_entries)} entries")
                else:
                    print(f"  [ERROR] Could not fetch {page_url}")

                time.sleep(0.15)

            chapters.append(
                {
                    "number": chap_num,
                    "titleSa": chap_title or f"अध्यायः {chap_num}",
                    "titleEn": f"Chapter {chap_num}",
                    "entries": merged_entries,
                }
            )

        out_file = f"{item['id']}.json"
        payload = {
            "id": item["id"],
            "category": item["category"],
            "titleSa": item["titleSa"],
            "titleEn": item["titleEn"],
            "teekaNameSa": item["teekaNameSa"],
            "teekaOptions": teeka_opts,
            "chapters": chapters,
        }
        with open(os.path.join(OUT_DIR, out_file), "w", encoding="utf-8") as f:
            json.dump(payload, f, ensure_ascii=False, indent=2)

        catalog.append(
            {
                "id": item["id"],
                "category": item["category"],
                "titleSa": item["titleSa"],
                "titleEn": item["titleEn"],
                "teekaNameSa": item["teekaNameSa"],
                "chapterCount": len(chapters),
                "file": out_file,
            }
        )

    with open(os.path.join(OUT_DIR, "catalog.json"), "w", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, indent=2)

    print(f"\nDone! Wrote {len(catalog)} texts to {OUT_DIR}")


if __name__ == "__main__":
    main()
