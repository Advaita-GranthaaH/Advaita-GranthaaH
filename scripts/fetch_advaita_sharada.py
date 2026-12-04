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
from urllib.parse import urljoin, urlparse, parse_qs

import requests
from bs4 import BeautifulSoup, Tag

BASE_URL = "https://advaitasharada.sringeri.net/"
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
        "keywords": ["ईशावास्य", "आनन्दगिरिटीका"],
        "slug": "Isha",
        "vyakhya": "AG",
        "pages": 1,
    },
    {
        "id": "kena_pada",
        "category": "upanishad",
        "titleSa": "केनोपनिषत् (पदभाष्यम्)",
        "titleEn": "Kena Upanishad (Pada Bhashya)",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["केन", "पदभाष्य"],
        "slug": "KenaPada",
        "vyakhya": "AG",
        "pages": 4,
    },
    {
        "id": "kena_vakya",
        "category": "upanishad",
        "titleSa": "केनोपनिषत् (वाक्यभाष्यम्)",
        "titleEn": "Kena Upanishad (Vakya Bhashya)",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["केन", "वाक्यभाष्य"],
        "slug": "KenaVakya",
        "vyakhya": "AG",
        "pages": 4,
    },
    {
        "id": "katha",
        "category": "upanishad",
        "titleSa": "कठोपनिषत्",
        "titleEn": "Katha Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["काठक"],
        "slug": "Kathaka",
        "vyakhya": "AG",
        "pages": 2,
    },
    {
        "id": "prashna",
        "category": "upanishad",
        "titleSa": "प्रश्नोपनिषत्",
        "titleEn": "Prashna Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["प्रश्न"],
        "slug": "Prashna",
        "vyakhya": "AG",
        "pages": 6,
    },
    {
        "id": "mundaka",
        "category": "upanishad",
        "titleSa": "मुण्डकोपनिषत्",
        "titleEn": "Mundaka Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["मुण्डक"],
        "slug": "Mundaka",
        "vyakhya": "AG",
        "pages": 3,
    },
    {
        "id": "mandukya",
        "category": "upanishad",
        "titleSa": "माण्डूक्योपनिषत्",
        "titleEn": "Mandukya Upanishad & Karika",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["माण्डूक्य"],
        "slug": "Mandukya",
        "vyakhya": "AG",
        "pages": 4,
    },
    {
        "id": "taittiriya",
        "category": "upanishad",
        "titleSa": "तैत्तिरीयोपनिषत्",
        "titleEn": "Taittiriya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["तैत्तिरीय"],
        "slug": "Taitiriya",
        "vyakhya": "AG",
        "pages": 3,
    },
    {
        "id": "aitareya",
        "category": "upanishad",
        "titleSa": "ऐतरेयोपनिषत्",
        "titleEn": "Aitareya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["ऐतरेय"],
        "slug": "Aitareya",
        "vyakhya": "AG",
        "pages": 3,
    },
    {
        "id": "chandogya",
        "category": "upanishad",
        "titleSa": "छान्दोग्योपनिषत्",
        "titleEn": "Chandogya Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["छान्दोग्य"],
        "slug": "Chandogya",
        "vyakhya": "AG",
        "pages": 8,
    },
    {
        "id": "brihadaranyaka",
        "category": "upanishad",
        "titleSa": "बृहदारण्यकोपनिषत्",
        "titleEn": "Brihadaranyaka Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["बृहदारण्यक"],
        "slug": "Brha",
        "vyakhya": "AG",
        "pages": 6,
    },
    # --- Nyaya Prasthanam (Brahma Sutras) ---
    {
        "id": "brahmasutra",
        "category": "brahmasutra",
        "titleSa": "ब्रह्मसूत्राणि",
        "titleEn": "Brahma Sutras",
        "teekaNameSa": "न्यायनिर्णयव्याख्या (आनन्दगिरिः)",
        "keywords": ["न्यायनिर्णय"],
        "slug": "BS",
        "vyakhya": "NN",
        "pages": 4,
    },
    # --- Smriti Prasthanam (Bhagavad Gita) ---
    {
        "id": "gita",
        "category": "gita",
        "titleSa": "श्रीमद्भगवद्गीता",
        "titleEn": "Srimad Bhagavad Gita",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["गीताभाष्य"],
        "slug": "Gita",
        "vyakhya": "AG",
        "pages": 18,
    },
]

UI_CHROME_SKIP = (
    "अद्वैतशारदा",
    "दक्षिणाम्नाय श्रीशारदापीठम्",
    "मुख्यपृष्ठम्",
    "अन्वेषणम्",
    "चिह्नितानि",
    "सङ्केताक्षराणि",
    "इतिहासः",
    "अभिप्रायः",
    "For feedback",
    "All rights reserved",
    "देवनागरी IAST",
)


def fetch_url(session: requests.Session, url: str, retries: int = 3) -> str | None:
    for attempt in range(retries):
        try:
            resp = session.get(url, headers=HEADERS, timeout=30)
            if resp.status_code == 200:
                resp.encoding = "utf-8"
                return resp.text
            print(f"  [WARN] HTTP {resp.status_code} for {url}")
        except requests.RequestException as exc:
            print(f"  [WARN] Attempt {attempt + 1} failed for {url}: {exc}")
        time.sleep(1.0 + attempt)
    return None


def discover_homepage_links(session: requests.Session) -> list[tuple[str, str]]:
    html = fetch_url(session, BASE_URL)
    if not html:
        return []
    soup = BeautifulSoup(html, "lxml")
    links = []
    for a in soup.find_all("a", href=True):
        text = " ".join(a.get_text(" ", strip=True).split())
        href = urljoin(BASE_URL, a["href"])
        if "/display/" in href:
            links.append((text, href))
    print(f"Discovered {len(links)} display links on homepage.")
    return links


def resolve_base_url(item: dict, homepage_links: list[tuple[str, str]]) -> tuple[str, str]:
    kws = item["keywords"]
    for text, href in homepage_links:
        if "/display/bhashyaVyakhya/" in href and all(k in text for k in kws):
            parsed = urlparse(href)
            parts = [p for p in parsed.path.split("/") if p]
            if len(parts) >= 3:
                slug = parts[2]
                qs = parse_qs(parsed.query)
                vyakhya = qs.get("vyakhya", [item["vyakhya"]])[0]
                return slug, vyakhya
    return item["slug"], item["vyakhya"]


def clean_text(text: str) -> str:
    return re.sub(r"\s+", " ", text or "").strip()


def ancestor_hints(tag: Tag) -> str:
    """Collects self + up to 4 ancestor classes/ids to identify moola/bhashya/teeka."""
    hints = []
    cur = tag
    for _ in range(5):
        if not cur or not isinstance(cur, Tag):
            break
        cls = " ".join(cur.get("class", []))
        tid = str(cur.get("id", ""))
        if cls:
            hints.append(cls)
        if tid:
            hints.append(tid)
        cur = cur.parent
    return " ".join(hints).lower()


def iter_leaf_blocks(root: Tag):
    """Yields block-level elements in document order that don't contain nested block tags."""
    block_tags = {"p", "div", "section", "article", "li", "blockquote", "h1", "h2", "h3", "h4", "h5", "h6"}
    for el in root.find_all(block_tags):
        # Skip if it wraps other block-level elements (we'll visit its children instead)
        if el.find(block_tags):
            continue
        txt = clean_text(el.get_text(" ", strip=True))
        if txt:
            yield el, txt


def split_inline_markers(text: str) -> list[tuple[str | None, str]]:
    """
    If a single paragraph combines Moola + भाष्यम् + आनन्दगिरिटीका,
    splits it cleanly into labeled segments.
    """
    pattern = re.compile(
        r"(आनन्दगिरिटीका\.?|न्यायनिर्णयव्याख्या\.?|न्यायनिर्णयः\.?|श्रीशाङ्करभाष्यम्\.?|भाष्यम्\.?)"
    )
    parts = pattern.split(text)
    if len(parts) <= 1:
        return [(None, text)]

    segments = []
    current_label = None
    for part in parts:
        p = part.strip()
        if not p:
            continue
        if any(k in p for k in ("आनन्दगिरि", "न्यायनिर्णय")):
            current_label = "teeka"
            segments.append(("teeka", p))
        elif "भाष्यम्" in p:
            current_label = "bhashya"
            segments.append(("bhashya", p))
        else:
            segments.append((current_label, p))
    return segments


def parse_chapter_html(html: str, page_num: int, debug_dump: bool = False) -> dict:
    soup = BeautifulSoup(html, "lxml")

    for tag in soup(["script", "style", "nav", "header", "footer"]):
        tag.decompose()

    title_el = soup.find(["h1", "h2", "h3"])
    chapter_title = clean_text(title_el.get_text(" ", strip=True)) if title_el else f"अध्यायः {page_num}"

    main_container = (
        soup.find(id="main")
        or soup.find(class_=re.compile(r"(content|display|bhashya|vyakhya|container)", re.I))
        or soup.body
        or soup
    )

    entries = []
    cur = {"moola": [], "bhashya": [], "teeka": []}
    current_heading = f"पाठः १"
    mode = "moola"
    idx = 1
    seen_texts = set()

    def flush():
        nonlocal idx, cur, current_heading
        if cur["moola"] or cur["bhashya"] or cur["teeka"]:
            entries.append(
                {
                    "id": f"{page_num}.{idx}",
                    "heading": current_heading,
                    "moola": "\n\n".join(cur["moola"]).strip(),
                    "bhashya": "\n\n".join(cur["bhashya"]).strip(),
                    "teeka": "\n\n".join(cur["teeka"]).strip(),
                }
            )
            idx += 1
            cur = {"moola": [], "bhashya": [], "teeka": []}
            current_heading = f"पाठः {idx}"

    for el, raw_txt in iter_leaf_blocks(main_container):
        if len(raw_txt) < 3 or raw_txt in seen_texts:
            continue
        if any(skip in raw_txt for skip in UI_CHROME_SKIP):
            continue
        seen_texts.add(raw_txt)

        hints = ancestor_hints(el)
        segments = split_inline_markers(raw_txt)

        for seg_label, txt in segments:
            # Determine layer from explicit inline marker, CSS hints, or Sanskrit text markers
            if seg_label == "teeka" or any(k in hints for k in ("vyakhya", "teeka", "tika", "anandagiri", "nyaya")):
                layer = "teeka"
            elif seg_label == "bhashya" or ("bhashya" in hints and "moola" not in hints):
                layer = "bhashya"
            elif any(k in hints for k in ("moola", "mantra", "shloka", "sutra", "verse")):
                layer = "moola"
            elif any(txt.startswith(k) for k in ("आनन्दगिरि", "न्यायनिर्णय", "व्याख्या")):
                layer = "teeka"
            elif txt.startswith("भाष्यम्") or txt.startswith("श्रीशाङ्करभाष्यम्"):
                layer = "bhashya"
            elif mode != "moola" and re.search(r"॥\s*[०-९0-9]+\s*॥\s*$", txt) and len(txt) < 500:
                layer = "moola"
            else:
                layer = mode

            # If we transitioned back to moola after having bhashya/teeka, start a new entry
            if layer == "moola" and (cur["bhashya"] or cur["teeka"] or (cur["moola"] and re.search(r"॥\s*[०-९0-9]+\s*॥", cur["moola"][-1]))):
                flush()

            mode = layer
            cur[layer].append(txt)

            if layer == "moola":
                m = re.search(r"॥\s*([०-९0-9]+)\s*॥", txt)
                if m:
                    current_heading = f"पाठः {m.group(1)}"

    flush()

    if debug_dump:
        classes = set()
        for t in main_container.find_all(True):
            for c in t.get("class", []):
                classes.add(c)
        print(f"    [DEBUG] Sample CSS classes on page: {sorted(classes)[:20]}")

    return {
        "number": page_num,
        "titleSa": chapter_title,
        "titleEn": f"Section {page_num}",
        "entries": entries,
    }


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    session = requests.Session()

    homepage_links = discover_homepage_links(session)
    catalog = []

    for item in TEXTS:
        slug, vyakhya = resolve_base_url(item, homepage_links)
        print(f"\nFetching {item['titleEn']} (slug={slug}, vyakhya={vyakhya}, pages={item['pages']})...")

        chapters = []
        for page_num in range(1, item["pages"] + 1):
            url = (
                f"{BASE_URL}display/bhashyaVyakhya/{slug}/devanagari"
                f"?vyakhya={vyakhya}&page={page_num}"
            )
            html = fetch_url(session, url)
            if not html:
                fallback_url = f"{BASE_URL}display/bhashya/{slug}/devanagari?page={page_num}"
                html = fetch_url(session, fallback_url)

            if html:
                chap = parse_chapter_html(html, page_num, debug_dump=(page_num == 1))
                m_cnt = sum(1 for e in chap["entries"] if e["moola"])
                b_cnt = sum(1 for e in chap["entries"] if e["bhashya"])
                t_cnt = sum(1 for e in chap["entries"] if e["teeka"])
                print(
                    f"  Page {page_num}/{item['pages']}: {len(chap['entries'])} entries "
                    f"(moola={m_cnt}, bhashya={b_cnt}, teeka={t_cnt})"
                )
                chapters.append(chap)
            else:
                print(f"  [ERROR] Could not fetch page {page_num} for {item['id']}")
            time.sleep(0.25)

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
