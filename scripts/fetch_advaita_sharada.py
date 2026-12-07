#!/usr/bin/env python3
"""
Fetches the complete Advaita GranthaaH corpus from https://advaitasharada.sringeri.net/
(Prasthana Trayi + Commentaries, Shankara & Post-Shankara Prakarana Granthas,
Stotras, and Disciple Works) and writes structured JSON files for offline reading
across Desktop (macOS/Windows) and Android.
"""

import argparse
import json
import os
import re
import time

import requests
from bs4 import BeautifulSoup, NavigableString, Tag

BASE_URL = "https://advaitasharada.sringeri.net"
OUT_DIR = os.environ.get("OUT_DIR", "corpus_json")

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept-Language": "sa,en-US;q=0.9,en;q=0.8",
}

SHANKARA = "श्रीशङ्करभगवत्पूज्यपादाः"

TEXTS = [
    # =========================================================================
    # 1. PRASTHANA TRAYI (13 Texts)
    # =========================================================================
    {
        "id": "isha",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "ईशावास्योपनिषत्",
        "titleEn": "Isha Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "isha-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AIS", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "kena_pada",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "केनोपनिषत् (पदभाष्यम्)",
        "titleEn": "Kena Upanishad (Pada Bhashya)",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kena-pada-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AKP", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "kena_vakya",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "केनोपनिषत् (वाक्यभाष्यम्)",
        "titleEn": "Kena Upanishad (Vakya Bhashya)",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kena-vakya-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AKV", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "katha",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "कठोपनिषत्",
        "titleEn": "Katha Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "kathaka-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AK", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "prashna",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "प्रश्नोपनिषत्",
        "titleEn": "Prashna Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "prashna-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AP", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "mundaka",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "मुण्डकोपनिषत्",
        "titleEn": "Mundaka Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "mundaka-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AM", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "mandukya",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "माण्डूक्योपनिषत्",
        "titleEn": "Mandukya Upanishad & Karika",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "mandukya-karika-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AY", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः / कारिका",
    },
    {
        "id": "taittiriya",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "तैत्तिरीयोपनिषत्",
        "titleEn": "Taittiriya Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिः • वनमाला • वार्तिकम्",
        "work": "taittiriya-bhashya",
        "startChunk": "1",
        "teekaOptions": [
            {"id": "AT", "nameSa": "आनन्दगिरिटीका"},
            {"id": "TVN", "nameSa": "वनमालाव्याख्या"},
            {"id": "TV", "nameSa": "तैत्तिरीयवार्तिकम्"},
        ],
        "entryLabel": "अनुवाकः",
    },
    {
        "id": "aitareya",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "ऐतरेयोपनिषत्",
        "titleEn": "Aitareya Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "aitareya-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AA", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "chandogya",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "छान्दोग्योपनिषत्",
        "titleEn": "Chandogya Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "chandogya-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AC", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "brihadaranyaka",
        "collection": "prasthana",
        "subCategory": "upanishad",
        "titleSa": "बृहदारण्यकोपनिषत्",
        "titleEn": "Brihadaranyaka Upanishad",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिः • वार्तिकम्",
        "work": "brihadaranyaka-bhashya",
        "startChunk": "1",
        "teekaOptions": [
            {"id": "AB", "nameSa": "आनन्दगिरिटीका"},
            {"id": "BRV", "nameSa": "बृहदारण्यकवार्तिकम्"},
        ],
        "entryLabel": "मन्त्रः",
    },
    {
        "id": "brahmasutra",
        "collection": "prasthana",
        "subCategory": "brahmasutra",
        "titleSa": "ब्रह्मसूत्राणि",
        "titleEn": "Brahma Sutras",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "रत्नप्रभा • न्यायनिर्णयः • भामती • पञ्चपादिका",
        "work": "brahmasutra-bhashya",
        "startChunk": "1",
        "teekaOptions": [
            {"id": "RP", "nameSa": "रत्नप्रभा"},
            {"id": "NY", "nameSa": "न्यायनिर्णयः (आनन्दगिरिः)"},
            {"id": "BM", "nameSa": "भामतीव्याख्या"},
            {"id": "PP", "nameSa": "पञ्चपादिका"},
        ],
        "entryLabel": "सूत्रम्",
        "mergeSplitChapters": True,
    },
    {
        "id": "gita",
        "collection": "prasthana",
        "subCategory": "gita",
        "titleSa": "श्रीमद्भगवद्गीता",
        "titleEn": "Srimad Bhagavad Gita",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "आनन्दगिरिटीका",
        "work": "bhagavadgita-bhashya",
        "startChunk": "1",
        "teekaOptions": [{"id": "AG", "nameSa": "आनन्दगिरिटीका"}],
        "entryLabel": "श्लोकः",
    },

    # =========================================================================
    # 2. PRAKARANA GRANTHAS — SHANKARA (5 Texts)
    # =========================================================================
    {
        "id": "vivekachudamani",
        "collection": "prakarana",
        "subCategory": "shankara",
        "titleSa": "विवेकचूडामणिः",
        "titleEn": "Vivekachudamani",
        "authorSa": f"{SHANKARA} (श्रीचन्द्रशेखरभारतीव्याख्या)",
        "proseLabelSa": "श्रीचन्द्रशेखरभारतीव्याख्या",
        "teekaNameSa": "",
        "work": "vivekachudamani",
        "startChunk": "1-1",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },
    {
        "id": "aparokshanubhuti",
        "collection": "prakarana",
        "subCategory": "shankara",
        "titleSa": "अपरोक्षानुभूतिः",
        "titleEn": "Aparokshanubhuti",
        "authorSa": SHANKARA,
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "aparoksanubhutih",
        "startChunk": "1",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },
    {
        "id": "shatashloki",
        "collection": "prakarana",
        "subCategory": "shankara",
        "titleSa": "शतश्लोकी",
        "titleEn": "Shatashloki",
        "authorSa": SHANKARA,
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "shatashloki",
        "startChunk": "0",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },
    {
        "id": "sarvavedanta_siddhanta",
        "collection": "prakarana",
        "subCategory": "shankara",
        "titleSa": "सर्ववेदान्तसिद्धान्तसारसङ्ग्रहः",
        "titleEn": "Sarva Vedanta Siddhanta Sara Sangraha",
        "authorSa": SHANKARA,
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "sarvavedantasiddhantasarasangraha",
        "startChunk": "0-1",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },
    {
        "id": "hastamalakiya_bhashya",
        "collection": "prakarana",
        "subCategory": "shankara",
        "titleSa": "हस्तामलकीयभाष्यम्",
        "titleEn": "Hastamalakiya Bhashya",
        "authorSa": SHANKARA,
        "proseLabelSa": "श्रीशाङ्करभाष्यम्",
        "teekaNameSa": "",
        "work": "hastamalakiya-bhashya",
        "startChunk": "0",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },

    # =========================================================================
    # 3. PRAKARANA GRANTHAS — POST-SHANKARA (6 Texts)
    # =========================================================================
    {
        "id": "vedantasara",
        "collection": "prakarana",
        "subCategory": "post",
        "titleSa": "वेदान्तसारः",
        "titleEn": "Vedantasara",
        "authorSa": "श्रीसदानन्दयोगीन्द्रसरस्वती",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "vedantasara",
        "startChunk": "0",
        "teekaOptions": [],
        "entryLabel": "प्रकरणम्",
    },
    {
        "id": "vedantaparibhasha",
        "collection": "prakarana",
        "subCategory": "post",
        "titleSa": "वेदान्तपरिभाषा",
        "titleEn": "Vedanta Paribhasha",
        "authorSa": "श्रीधर्मराजाध्वरीन्द्रः",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "vedantaparibhasha",
        "startChunk": "1",
        "teekaOptions": [],
        "entryLabel": "प्रकरणम्",
    },
    {
        "id": "advaitasiddhi",
        "collection": "prakarana",
        "subCategory": "post",
        "titleSa": "अद्वैतसिद्धिः",
        "titleEn": "Advaita Siddhi",
        "authorSa": "श्रीमत्परमहंसमधुसूदनसरस्वती",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "advaitasiddhi",
        "startChunk": "1",
        "teekaOptions": [],
        "entryLabel": "विभागः",
    },
    {
        "id": "siddhantalesha",
        "collection": "prakarana",
        "subCategory": "post",
        "titleSa": "शास्त्रसिद्धान्तलेशसङ्ग्रहः",
        "titleEn": "Shastra Siddhantalesha Sangraha",
        "authorSa": "श्रीमदप्पय्यदीक्षितः",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "कृष्णालङ्कारः",
        "work": "shastra-siddanthalesha-sangraha",
        "startChunk": "1",
        "teekaOptions": [{"id": "SLSK", "nameSa": "कृष्णालङ्कारः"}],
        "entryLabel": "विभागः",
    },
    {
        "id": "vivaranaprameya",
        "collection": "prakarana",
        "subCategory": "post",
        "titleSa": "विवरणप्रमेयसङ्ग्रहः",
        "titleEn": "Vivaranaprameya Sangraha",
        "authorSa": "श्रीविद्यारण्यमुनिः",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "vivaranaprameyasangraha",
        "startChunk": "1",
        "teekaOptions": [],
        "entryLabel": "विभागः",
    },
    {
        "id": "nyayarakshamani",
        "collection": "prakarana",
        "subCategory": "post",
        "titleSa": "न्यायरक्षामणिः",
        "titleEn": "Nyayarakshamani",
        "authorSa": "श्रीमदप्पय्यदीक्षितः",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "nyayarakshamani",
        "startChunk": "1-1",
        "teekaOptions": [],
        "entryLabel": "विभागः",
    },

    # =========================================================================
    # 4. STOTRAS (13 Texts: Dakshinamurti + 12 Pancharatna Stotras)
    # =========================================================================
    {
        "id": "sridakshinamurti_stotram",
        "collection": "stotra",
        "subCategory": "stotra",
        "titleSa": "श्रीदक्षिणामूर्तिस्तोत्रम्",
        "titleEn": "Sri Dakshinamurti Stotram",
        "authorSa": SHANKARA,
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "sridaksinamurtistotram",
        "startChunk": "1",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },

    # =========================================================================
    # 5. SHISHYA GRANTHAS (2 Texts)
    # =========================================================================
    {
        "id": "hastamalakiyam",
        "collection": "shishya",
        "subCategory": "shishya",
        "titleSa": "हस्तामलकीयम्",
        "titleEn": "Hastamalakiyam",
        "authorSa": "श्रीहस्तामलकाचार्यः",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "hastamalakiyam",
        "startChunk": "0",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },
    {
        "id": "shrutisarasamuddharanam",
        "collection": "shishya",
        "subCategory": "shishya",
        "titleSa": "श्रुतिसारसमुद्धरणम्",
        "titleEn": "Shrutisara Samuddharanam",
        "authorSa": "श्रीतोटकाचार्यः",
        "proseLabelSa": "मूलपाठः",
        "teekaNameSa": "",
        "work": "shrutisarasamuddharanam",
        "startChunk": "0",
        "teekaOptions": [],
        "entryLabel": "श्लोकः",
    },
]

PANCHARATNA_STOTRAS = [
    ("ganesha_pancharatnam", "1", "श्रीगणेशपञ्चरत्नम्", "Sri Ganesha Pancharatnam"),
    ("shiva_panchakshara", "2", "शिवपञ्चाक्षरस्तोत्रम्", "Shiva Panchakshara Stotram"),
    ("lakshmi_nrisimha", "3", "श्रीलक्ष्मीनृसिंहपञ्चरत्नम्", "Sri Lakshmi Nrisimha Pancharatnam"),
    ("hanumat_pancharatnam", "4", "हनुमत्पञ्चरत्नम्", "Hanumat Pancharatnam"),
    ("upadesha_panchakam", "5", "उपदेशपञ्चकम्", "Upadesha Panchakam"),
    ("advaita_pancharatnam", "6", "अद्वैतपञ्चरत्नम्", "Advaita Pancharatnam"),
    ("yati_panchakam", "7", "यतिपञ्चकम्", "Yati Panchakam"),
    ("maya_panchakam", "8", "मायापञ्चकम्", "Maya Panchakam"),
    ("meenakshi_pancharatnam", "9", "मीनाक्षीपञ्चकम्", "Meenakshi Panchakam"),
    ("jagrat_panchakam", "10", "जाग्रत्पञ्चकम् - विवेकपञ्चकम्", "Jagrat / Viveka Panchakam"),
    ("manisha_panchakam", "11", "मनीषापञ्चकम्", "Manisha Panchakam"),
    ("kashi_panchakam", "12", "काशीपञ्चकम्", "Kashi Panchakam"),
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


INLINE_AFTER_DANDA_NUM_RE = re.compile(
    r"(॥\s*[०-९0-9]+\s*॥)[ \t]*(?![ \t\n]|$|[०-९0-9]+\s*॥|॥|[”\"'’\)\]°।,;:]|इति(?=\s|$|[।॥]))"
)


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
    txt = clean_text(soup.get_text(" " if not preserve_breaks else ""))
    if preserve_breaks and txt:
        txt = INLINE_AFTER_DANDA_NUM_RE.sub(r"\1\n", txt)
    return txt


def discover_chunks(session: requests.Session, work: str, start_chunk: str = "1") -> list[tuple[str, str]]:
    first_url = f"{BASE_URL}/read/{work}/{start_chunk}"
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
        chunks.append((start_chunk, "प्रथमः विभागः"))
    return chunks


def extract_sidebar_metadata(soup: BeautifulSoup) -> tuple[dict[str, str], dict[str, str]]:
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
            section_map[target_id] = label
    return section_map, adhikarana_map


def to_devanagari(n: int) -> str:
    digits = "०१२३४५६७८९"
    return "".join(digits[int(ch)] if ch.isdigit() else ch for ch in str(n))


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
    chapter_title = re.sub(r"\s*\([०-९0-9]+\)\s*$", "", chapter_title).strip()

    section_map, adhikarana_map = extract_sidebar_metadata(soup)

    entries = []
    idx = start_idx
    sub_heading = ""

    def new_cur(heading: str, base_heading: str = "", part_num: int = 1) -> dict:
        return {
            "heading": heading,
            "baseHeading": base_heading or heading,
            "partNum": part_num,
            "subSection": sub_heading,
            "adhikarana": "",
            "moola": [],
            "bhashya": [],
            "teekas": {vy_id: [] for vy_id in vy_maps},
        }

    cur = new_cur("उपोद्घातः", base_heading="उपोद्घातः", part_num=1)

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

    def flush(is_continuation: bool = False):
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
            if is_continuation:
                next_part = cur["partNum"] + 1
                base_h = cur["baseHeading"]
                cur = new_cur(
                    f"{base_h} ({to_devanagari(next_part)})",
                    base_heading=base_h,
                    part_num=next_part,
                )
            else:
                cur = new_cur(f"{entry_label} {to_devanagari(idx)}")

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
                cur["baseHeading"] = heading_txt
                cur["partNum"] = 1
            append_teeka_for(unit_id)
            continue

        if "verse" in classes:
            if has_content(cur):
                flush()

            uvaca_el = unit.select_one(".uvaca")
            uvaca_txt = extract_html_text(uvaca_el, preserve_breaks=False) if uvaca_el else ""
            verse_text_el = unit.select_one(".verse-text")
            verse_txt = extract_html_text(verse_text_el or unit, preserve_breaks=True)
            if uvaca_txt and verse_text_el:
                moola_txt = f"{uvaca_txt}\n{verse_txt}" if verse_txt else uvaca_txt
            else:
                moola_txt = verse_txt
            verse_no_el = unit.select_one(".verse-no")
            v_no = clean_text(verse_no_el.get_text(" ", strip=True)) if verse_no_el else ""

            adh = adhikarana_map.get(unit_id, "")
            if adh:
                cur["adhikarana"] = adh

            base_h = f"{entry_label} {v_no}" if v_no else f"{entry_label} {to_devanagari(idx)}"
            cur["subSection"] = sub_heading
            cur["heading"] = f"{sub_heading} • {base_h}" if sub_heading else base_h

            if moola_txt:
                cur["moola"].append(moola_txt)
            append_teeka_for(unit_id)
            continue

        prose_txt = extract_html_text(unit, preserve_breaks=True)
        if prose_txt:
            cur["bhashya"].append(prose_txt)
        append_teeka_for(unit_id)

        # For pure-prose sections (no verses), split into readable cards every ~1500 chars
        if not cur["moola"] and sum(len(p) for p in cur["bhashya"]) >= 1500 and len(cur["bhashya"]) >= 3:
            flush(is_continuation=True)

    flush()
    return chapter_title, entries, idx


def division_unit_for(item: dict) -> tuple[str, str]:
    bid = item["id"]
    col = item.get("collection", "")
    if bid == "vishnu_sahasranama":
        return ("विभागः", "विभागाः")
    if col == "stotra":
        return ("स्तोत्रम्", "स्तोत्राणि")
    if bid == "isha":
        return ("विभागः", "विभागाः")
    if bid in ("kena_pada", "kena_vakya"):
        return ("खण्डः", "खण्डाः")
    if bid == "prashna":
        return ("प्रश्नः", "प्रश्नाः")
    if bid == "mundaka":
        return ("मुण्डकम्", "मुण्डकानि")
    if bid == "mandukya":
        return ("प्रकरणम्", "प्रकरणानि")
    if bid == "taittiriya":
        return ("वल्ली", "वल्ल्यः")
    if bid in ("vivekachudamani", "sarvavedanta_siddhanta"):
        return ("विभागः", "विभागाः")
    if bid in (
        "aparokshanubhuti",
        "shatashloki",
        "hastamalakiya_bhashya",
        "vedantasara",
        "hastamalakiyam",
        "shrutisarasamuddharanam",
    ):
        return ("प्रकरणम्", "प्रकरणानि")
    if bid in ("vedantaparibhasha", "advaitasiddhi", "siddhantalesha"):
        return ("परिच्छेदः", "परिच्छेदाः")
    if bid == "vivaranaprameya":
        return ("सूत्रम्", "सूत्राणि")
    return ("अध्यायः", "अध्यायाः")


def write_book_and_catalog_entry(item: dict, chapters: list[dict], catalog: list[dict]):
    out_file = f"{item['id']}.json"
    teeka_opts = item.get("teekaOptions", [])
    unit_sa, unit_plural_sa = division_unit_for(item)
    payload = {
        "id": item["id"],
        "collection": item["collection"],
        "category": item["subCategory"],
        "titleSa": item["titleSa"],
        "titleEn": item["titleEn"],
        "authorSa": item.get("authorSa", ""),
        "proseLabelSa": item.get("proseLabelSa", "श्रीशाङ्करभाष्यम्"),
        "teekaNameSa": item.get("teekaNameSa", ""),
        "teekaOptions": teeka_opts,
        "chapterUnitSa": unit_sa,
        "chapterUnitPluralSa": unit_plural_sa,
        "chapters": chapters,
    }
    with open(os.path.join(OUT_DIR, out_file), "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)

    catalog.append(
        {
            "id": item["id"],
            "collection": item["collection"],
            "category": item["subCategory"],
            "titleSa": item["titleSa"],
            "titleEn": item["titleEn"],
            "authorSa": item.get("authorSa", ""),
            "teekaNameSa": item.get("teekaNameSa", ""),
            "teekaNames": [t["nameSa"] for t in teeka_opts],
            "chapterCount": len(chapters),
            "chapterUnitSa": unit_sa,
            "chapterUnitPluralSa": unit_plural_sa,
            "file": out_file,
        }
    )


def main():
    global OUT_DIR
    parser = argparse.ArgumentParser(
        description="Fetch Advaita GranthaaH corpus JSON files from advaitasharada.sringeri.net."
    )
    parser.add_argument(
        "--out-dir",
        default=OUT_DIR,
        help="Directory to write JSON corpus files (default: corpus_json or $OUT_DIR).",
    )
    parser.add_argument(
        "--curated-only",
        action="store_true",
        help="Only merge scripts/curated/*.json into an existing --out-dir without scraping advaitasharada.",
    )
    args = parser.parse_args()
    OUT_DIR = args.out_dir

    os.makedirs(OUT_DIR, exist_ok=True)
    if args.curated_only:
        cat_path = os.path.join(OUT_DIR, "catalog.json")
        catalog = json.load(open(cat_path, encoding="utf-8")) if os.path.exists(cat_path) else []
        merge_curated_books(OUT_DIR, catalog)
        with open(cat_path, "w", encoding="utf-8") as f:
            json.dump(catalog, f, ensure_ascii=False, indent=2)
        print(f"Merged curated books into {OUT_DIR} (catalog now has {len(catalog)} texts)")
        return

    session = requests.Session()
    catalog = []

    for item in TEXTS:
        work = item["work"]
        teeka_opts = item.get("teekaOptions", [])
        primary_vy_id = teeka_opts[0]["id"] if teeka_opts else ""
        merge_split = item.get("mergeSplitChapters", False)
        chunks = discover_chunks(session, work, item.get("startChunk", "1"))
        print(f"\nFetching {item['titleEn']} (work={work}, teekas={[t['id'] for t in teeka_opts]}, chunks={len(chunks)})...")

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

                time.sleep(0.12)

            chapters.append(
                {
                    "number": chap_num,
                    "titleSa": chap_title or f"अध्यायः {chap_num}",
                    "titleEn": f"Chapter {chap_num}",
                    "entries": merged_entries,
                }
            )

        write_book_and_catalog_entry(item, chapters, catalog)

    # Fetch 12 individual Pancharatna / Panchakam Stotras
    print("\nFetching Pancharatna Stotras (12 works)...")
    for sid, chunk_slug, title_sa, title_en in PANCHARATNA_STOTRAS:
        page_url = f"{BASE_URL}/read/pancharatna-stotrani/{chunk_slug}"
        html = fetch_url(session, page_url)
        if html:
            chap_title, ents, _ = parse_chunk_entries(
                html=html,
                vy_maps={},
                primary_vy_id="",
                chapter_num=1,
                fallback_title=title_sa,
                entry_label="श्लोकः",
                start_idx=1,
            )
            stotra_item = {
                "id": sid,
                "collection": "stotra",
                "subCategory": "stotra",
                "titleSa": title_sa,
                "titleEn": title_en,
                "authorSa": SHANKARA,
                "proseLabelSa": "मूलपाठः",
                "teekaNameSa": "",
                "teekaOptions": [],
            }
            write_book_and_catalog_entry(
                stotra_item,
                [{"number": 1, "titleSa": chap_title or title_sa, "titleEn": "Stotram", "entries": ents}],
                catalog,
            )
            print(f"  {title_en}: {len(ents)} entries")
        else:
            print(f"  [ERROR] Could not fetch {page_url}")
        time.sleep(0.12)

    merge_curated_books(OUT_DIR, catalog)

    with open(os.path.join(OUT_DIR, "catalog.json"), "w", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, indent=2)

    print(f"\nDone! Wrote {len(catalog)} texts to {OUT_DIR}")


def merge_curated_books(out_dir: str, catalog: list[dict]):
    """Merge static curated texts (e.g., scripts/curated/*.json) into out_dir and catalog."""
    curated_dir = os.path.join(os.path.dirname(os.path.abspath(__file__)), "curated")
    if not os.path.isdir(curated_dir):
        return
    existing_ids = {c["id"] for c in catalog}
    for fname in sorted(os.listdir(curated_dir)):
        if not fname.endswith(".json"):
            continue
        src = os.path.join(curated_dir, fname)
        with open(src, encoding="utf-8") as f:
            book = json.load(f)
        bid = book["id"]
        out_file = f"{bid}.json"
        with open(os.path.join(out_dir, out_file), "w", encoding="utf-8") as f:
            json.dump(book, f, ensure_ascii=False, indent=2)
        teeka_opts = book.get("teekaOptions", [])
        unit_sa, unit_plural_sa = division_unit_for(book)
        cat_entry = {
            "id": bid,
            "collection": book["collection"],
            "category": book.get("category", book["collection"]),
            "titleSa": book["titleSa"],
            "titleEn": book["titleEn"],
            "authorSa": book.get("authorSa", ""),
            "teekaNameSa": book.get("teekaNameSa", ""),
            "teekaNames": [t["nameSa"] for t in teeka_opts],
            "chapterCount": len(book.get("chapters", [])),
            "chapterUnitSa": book.get("chapterUnitSa") or unit_sa,
            "chapterUnitPluralSa": book.get("chapterUnitPluralSa") or unit_plural_sa,
            "file": out_file,
        }
        if bid in existing_ids:
            for idx, c in enumerate(catalog):
                if c["id"] == bid:
                    catalog[idx] = cat_entry
                    break
        else:
            catalog.append(cat_entry)
            existing_ids.add(bid)
        print(f"  Merged curated book: {book['titleEn']} ({out_file})")


if __name__ == "__main__":
    main()
