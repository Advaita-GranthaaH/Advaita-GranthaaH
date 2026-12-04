#!/usr/bin/env python3
"""
Fetches the Prasthana Trayi corpus (10 Upanishads, Brahma Sutras, Bhagavad Gita)
with Moola Mantra/Shloka/Sutra, Sri Shankara Bhashya, and Anandagiri Teeka
(Nyayanirnaya for Brahma Sutras) from https://advaitasharada.sringeri.net/
and writes structured JSON files into app/src/main/assets/prasthana_trayi/
for 100% offline reading in the Android APK.
"""

import json
import os
import re
import time
from urllib.parse import urljoin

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
        "vy": "AIS",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "kena_pada",
        "category": "upanishad",
        "titleSa": "केनोपनिषत् (पदभाष्यम्)",
        "titleEn": "Kena Upanishad (Pada Bhashya)",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kena-pada-bhashya",
        "vy": "AKP",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "kena_vakya",
        "category": "upanishad",
        "titleSa": "केनोपनिषत् (वाक्यभाष्यम्)",
        "titleEn": "Kena Upanishad (Vakya Bhashya)",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kena-vakya-bhashya",
        "vy": "AKV",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "katha",
        "category": "upanishad",
        "titleSa": "कठोपनिषत्",
        "titleEn": "Katha Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kathaka-bhashya",
        "vy": "AK",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "prashna",
        "category": "upanishad",
        "titleSa": "प्रश्नोपनिषत्",
        "titleEn": "Prashna Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "prashna-bhashya",
        "vy": "AP",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "mundaka",
        "category": "upanishad",
        "titleSa": "मुण्डकोपनिषत्",
        "titleEn": "Mundaka Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "mundaka-bhashya",
        "vy": "AM",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "mandukya",
        "category": "upanishad",
        "titleSa": "माण्डूक्योपनिषत्",
        "titleEn": "Mandukya Upanishad & Karika",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "mandukya-karika-bhashya",
        "vy": "AY",
        "entryLabel": "मन्त्रः / कारिका",
    },
    {
        "id": "taittiriya",
        "category": "upanishad",
        "titleSa": "तैत्तिरीयोपनिषत्",
        "titleEn": "Taittiriya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "taittiriya-bhashya",
        "vy": "AT",
        "entryLabel": "अनुवाकः",
    },
    {
        "id": "aitareya",
        "category": "upanishad",
        "titleSa": "ऐतरेयोपनिषत्",
        "titleEn": "Aitareya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "aitareya-bhashya",
        "vy": "AA",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "chandogya",
        "category": "upanishad",
        "titleSa": "छान्दोग्योपनिषत्",
        "titleEn": "Chandogya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "chandogya-bhashya",
        "vy": "AC",
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "brihadaranyaka",
        "category": "upanishad",
        "titleSa": "बृहदारण्यकोपनिषत्",
        "titleEn": "Brihadaranyaka Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "brihadaranyaka-bhashya",
        "vy": "AB",
        "entryLabel": "मन्त्रः",
    },
    # --- Nyaya Prasthanam (Brahma Sutras) ---
    {
        "id": "brahmasutra",
        "category": "brahmasutra",
        "titleSa": "ब्रह्मसूत्राणि",
        "titleEn": "Brahma Sutras",
        "teekaNameSa": "न्यायनिर्णयव्याख्या (आनन्दगिरिः)",
        "work": "brahmasutra-bhashya",
        "vy": "NY",
        "entryLabel": "सूत्रम्",
    },
    # --- Smriti Prasthanam (Bhagavad Gita) ---
    {
        "id": "gita",
        "category": "gita",
        "titleSa": "श्रीमद्भगवद्गीता",
        "titleEn": "Srimad Bhagavad Gita",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "bhagavadgita-bhashya",
        "vy": "AG",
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
    # Strip invisible soft hyphens inserted for Devanagari line-breaking
    text = text.replace("\u00ad", "").replace("\u200b", "")
    # Collapse spaces/tabs per line while preserving explicit newlines
    lines = [re.sub(r"[ \t]+", " ", line).strip() for line in text.splitlines()]
    return "\n".join(line for line in lines if line)


def extract_html_text(el: Tag | str, preserve_breaks: bool = True) -> str:
    if isinstance(el, str):
        soup = BeautifulSoup(el, "lxml")
    else:
        soup = el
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


def parse_chunk(
    html: str,
    vy_data: dict | None,
    chapter_num: int,
    fallback_title: str,
    entry_label: str,
) -> dict:
    soup = BeautifulSoup(html, "lxml")
    main = soup.select_one("main.text") or soup.select_one("main") or soup.body

    head_el = main.select_one(".chapter-head")
    chapter_title = clean_text(head_el.get_text(" ", strip=True)) if head_el else fallback_title
    if not chapter_title:
        chapter_title = fallback_title

    vy_map = vy_data if isinstance(vy_data, dict) else {}

    entries = []
    cur = {"heading": "उपोद्घातः", "moola": [], "bhashya": [], "teeka": []}
    sub_heading = ""
    idx = 1

    def append_teeka_for(unit_id: str | None):
        if not unit_id or unit_id not in vy_map:
            return
        for item in vy_map[unit_id]:
            raw_html = item.get("html", "")
            txt = extract_html_text(raw_html, preserve_breaks=True)
            if txt:
                cur["teeka"].append(txt)

    def flush():
        nonlocal idx, cur
        if cur["moola"] or cur["bhashya"] or cur["teeka"]:
            entries.append(
                {
                    "id": f"{chapter_num}.{idx}",
                    "heading": cur["heading"],
                    "moola": "\n\n".join(cur["moola"]).strip(),
                    "bhashya": "\n\n".join(cur["bhashya"]).strip(),
                    "teeka": "\n\n".join(cur["teeka"]).strip(),
                }
            )
            idx += 1
            cur = {"heading": f"{entry_label} {idx}", "moola": [], "bhashya": [], "teeka": []}

    for unit in main.select(".unit"):
        classes = set(unit.get("class", []))
        unit_id = unit.get("id", "")

        if "kind-heading" in classes:
            heading_txt = extract_html_text(unit, preserve_breaks=False)
            if heading_txt:
                # If we already accumulated content, flush before starting a new section heading
                if cur["moola"] or cur["bhashya"] or cur["teeka"]:
                    flush()
                sub_heading = heading_txt
                cur["heading"] = heading_txt
            append_teeka_for(unit_id)
            continue

        if "verse" in classes:
            # New Moola verse/sutra/shloka starts a new entry if the current one already has content
            if cur["moola"] or cur["bhashya"] or cur["teeka"]:
                flush()

            verse_text_el = unit.select_one(".verse-text")
            verse_no_el = unit.select_one(".verse-no")
            moola_txt = extract_html_text(verse_text_el or unit, preserve_breaks=True)
            v_no = clean_text(verse_no_el.get_text(" ", strip=True)) if verse_no_el else ""

            if v_no:
                base_h = f"{entry_label} {v_no}"
            else:
                base_h = f"{entry_label} {idx}"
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

    return {
        "number": chapter_num,
        "titleSa": chapter_title,
        "titleEn": f"Section {chapter_num}",
        "entries": entries,
    }


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    session = requests.Session()
    catalog = []

    for item in TEXTS:
        work = item["work"]
        vy = item["vy"]
        chunks = discover_chunks(session, work)
        print(f"\nFetching {item['titleEn']} (work={work}, vy={vy}, chunks={len(chunks)})...")

        chapters = []
        for idx, (chunk_slug, chunk_title) in enumerate(chunks, start=1):
            page_url = f"{BASE_URL}/read/{work}/{chunk_slug}"
            vy_url = f"{BASE_URL}/vyakhya/{work}/{chunk_slug}.{vy}.json"

            html = fetch_url(session, page_url)
            vy_data = fetch_json(session, vy_url)

            if html:
                chap = parse_chunk(
                    html=html,
                    vy_data=vy_data,
                    chapter_num=idx,
                    fallback_title=chunk_title or f"अध्यायः {idx}",
                    entry_label=item["entryLabel"],
                )
                m_cnt = sum(1 for e in chap["entries"] if e["moola"])
                b_cnt = sum(1 for e in chap["entries"] if e["bhashya"])
                t_cnt = sum(1 for e in chap["entries"] if e["teeka"])
                print(
                    f"  Chunk {idx}/{len(chunks)} ({chunk_slug}): {len(chap['entries'])} entries "
                    f"(moola={m_cnt}, bhashya={b_cnt}, teeka={t_cnt})"
                )
                chapters.append(chap)
            else:
                print(f"  [ERROR] Could not fetch {page_url}")

            time.sleep(0.15)

        out_file = f"{item['id']}.json"
        payload = {
            "id": item["id"],
            "category": item["category"],
            "titleSa": item["titleSa"],
            "titleEn": item["titleEn"],
            "teekaNameSa": item["teekaNameSa"],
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
