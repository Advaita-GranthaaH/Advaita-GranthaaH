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
from bs4 import BeautifulSoup

BASE_URL = "https://advaitasharada.sringeri.net/"
OUT_DIR = os.path.join("app", "src", "main", "assets", "prasthana_trayi")

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept-Language": "sa,en-US;q=0.9,en;q=0.8",
}

# Canonical Prasthana Trayi catalog with fallback URLs & chapter counts.
# Homepage link discovery will override vyakhya/bhashya URLs if found.
TEXTS = [
    # --- Shruti Prasthanam (10 Principal Upanishads) ---
    {
        "id": "isha",
        "category": "upanishad",
        "titleSa": "ईशावास्योपनिषत्",
        "titleEn": "Isha Upanishad",
        "teekaNameSa": "आनन्दगिरिटीका",
        "keywords": ["ईशावास्य", "isha"],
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
        "keywords": ["काठक", "कठोपनिष"],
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
        "keywords": ["गीताभाष्य", "आनन्दगिरिटीका"],
        "slug": "Gita",
        "vyakhya": "AG",
        "pages": 18,
    },
]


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
    """Returns list of (link_text, absolute_url) from advaitasharada homepage."""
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
    """
    Finds the best bhashyaVyakhya URL (or bhashya fallback) for an item.
    Returns (slug, vyakhya_code).
    """
    kws = item["keywords"]
    for text, href in homepage_links:
        if "/display/bhashyaVyakhya/" in href and all(k in text for k in kws):
            parsed = urlparse(href)
            parts = [p for p in parsed.path.split("/") if p]
            # Path is typically /display/bhashyaVyakhya/<Slug>[/devanagari]
            if len(parts) >= 3:
                slug = parts[2]
                qs = parse_qs(parsed.query)
                vyakhya = qs.get("vyakhya", [item["vyakhya"]])[0]
                return slug, vyakhya
    return item["slug"], item["vyakhya"]


def clean_text(text: str) -> str:
    text = re.sub(r"\s+", " ", text or "").strip()
    return text


def parse_chapter_html(html: str, page_num: int) -> dict:
    """
    Parses an Advaita Sharada display page into structured entries
    (moola, bhashya, teeka). Handles both class-tagged blocks and
    generic text-marker fallback so no content is lost.
    """
    soup = BeautifulSoup(html, "lxml")

    # Remove navigation, scripts, styles, headers, footers
    for tag in soup(["script", "style", "nav", "header", "footer"]):
        tag.decompose()

    # Extract chapter title if present
    title_el = soup.find(["h1", "h2", "h3"])
    chapter_title = clean_text(title_el.get_text(" ", strip=True)) if title_el else f"अध्यायः {page_num}"

    entries = []

    # Strategy 1: Look for Advaita Sharada semantic containers
    # Common classes on advaitasharada: moola / sutra / mantra / shloka, bhashya, vyakhya / tika
    main_container = (
        soup.find(id="main")
        or soup.find(class_=re.compile(r"(content|display|text|container)", re.I))
        or soup.body
        or soup
    )

    # Try grouping by verse/sutra blocks if present
    verse_blocks = main_container.find_all(
        lambda t: t.name in ("div", "section", "article")
        and t.get("id")
        and re.match(r"^(BG|BS|IS|Ke|Ka|PR|MD|MN|T|A|Ch|BR|bhashya)", str(t.get("id")), re.I)
    )

    if verse_blocks:
        current_moola = []
        current_bhashya = []
        current_teeka = []
        current_heading = f"खण्डः {page_num}"

        def flush_entry(idx: int):
            if current_moola or current_bhashya or current_teeka:
                entries.append(
                    {
                        "id": f"{page_num}.{idx}",
                        "heading": current_heading,
                        "moola": "\n\n".join(current_moola).strip(),
                        "bhashya": "\n\n".join(current_bhashya).strip(),
                        "teeka": "\n\n".join(current_teeka).strip(),
                    }
                )

        idx = 1
        for blk in verse_blocks:
            cls_str = " ".join(blk.get("class", [])).lower()
            blk_id = str(blk.get("id", "")).lower()
            txt = clean_text(blk.get_text(" ", strip=True))
            if not txt:
                continue

            if "vyakhya" in cls_str or "tika" in cls_str or "teeka" in cls_str or "आनन्दगिरि" in txt[:40] or "न्यायनिर्णय" in txt[:40]:
                current_teeka.append(txt)
            elif "bhashya" in cls_str or "bhashya" in blk_id or txt.startswith("भाष्यम्"):
                current_bhashya.append(txt)
            else:
                if current_moola or current_bhashya or current_teeka:
                    flush_entry(idx)
                    idx += 1
                    current_moola, current_bhashya, current_teeka = [], [], []
                current_moola.append(txt)
                # Try extracting verse number from ॥ N ॥
                m = re.search(r"॥\s*([०-९0-9]+)\s*॥", txt)
                current_heading = f"पाठः {m.group(1)}" if m else f"पाठः {idx}"

        flush_entry(idx)

    # Strategy 2: Fallback paragraph-level classification by Sanskrit markers
    if not entries:
        paragraphs = [
            clean_text(p.get_text(" ", strip=True))
            for p in main_container.find_all(["p", "div", "li"], recursive=True)
        ]
        # Deduplicate nested divs by keeping leaf-like or distinct paragraphs
        seen = set()
        filtered = []
        for p in paragraphs:
            if len(p) < 4 or p in seen:
                continue
            # Skip UI chrome
            if any(skip in p for skip in ["अद्वैतशारदा", "मुख्यपृष्ठम्", "For feedback", "All rights reserved", "देवनागरी IAST"]):
                continue
            seen.add(p)
            filtered.append(p)

        mode = "moola"
        cur = {"moola": [], "bhashya": [], "teeka": []}
        idx = 1

        for p in filtered:
            if p.startswith("भाष्यम्") or "भाष्यम्" in p[:20]:
                mode = "bhashya"
                cur["bhashya"].append(p)
            elif any(k in p[:35] for k in ["आनन्दगिरिटीका", "न्यायनिर्णय", "आनन्दज्ञान", "व्याख्या"]):
                mode = "teeka"
                cur["teeka"].append(p)
            elif re.search(r"॥\s*[०-९0-9]+\s*॥\s*$", p) and mode != "moola" and len(p) < 450:
                # Likely a new Moola mantra/shloka/sutra!
                if cur["moola"] or cur["bhashya"] or cur["teeka"]:
                    entries.append(
                        {
                            "id": f"{page_num}.{idx}",
                            "heading": f"पाठः {idx}",
                            "moola": "\n\n".join(cur["moola"]),
                            "bhashya": "\n\n".join(cur["bhashya"]),
                            "teeka": "\n\n".join(cur["teeka"]),
                        }
                    )
                    idx += 1
                    cur = {"moola": [], "bhashya": [], "teeka": []}
                mode = "moola"
                cur["moola"].append(p)
            else:
                cur[mode].append(p)

        if cur["moola"] or cur["bhashya"] or cur["teeka"]:
            entries.append(
                {
                    "id": f"{page_num}.{idx}",
                    "heading": f"पाठः {idx}",
                    "moola": "\n\n".join(cur["moola"]),
                    "bhashya": "\n\n".join(cur["bhashya"]),
                    "teeka": "\n\n".join(cur["teeka"]),
                }
            )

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
                # Fallback to bhashya-only if bhashyaVyakhya fails
                fallback_url = f"{BASE_URL}display/bhashya/{slug}/devanagari?page={page_num}"
                html = fetch_url(session, fallback_url)

            if html:
                chap = parse_chapter_html(html, page_num)
                chapters.append(chap)
                print(f"  Page {page_num}/{item['pages']}: {len(chap['entries'])} entries")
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
