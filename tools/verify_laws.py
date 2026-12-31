#!/usr/bin/env python3
"""Validate the canonical data, the two copies, and optionally a packaged APK."""
import argparse
from collections import Counter
import json
from pathlib import Path
import subprocess
import sys
from zipfile import ZipFile

BASE = Path(__file__).resolve().parents[1]
DATA = BASE / "data"
ANDROID = BASE / "app/src/main/assets/laws"
WEB = BASE / "website"
COUNTS = {
    "constitution": 144, "civil-code": 1383, "penal-code": 506,
    "civil-procedure": 325, "criminal-procedure": 373, "personal-status": 94,
    "jaafari-code": 337,
}
FLAGS = {"civil-code": 45, "penal-code": 1, "civil-procedure": 1, "criminal-procedure": 2}
REPEALED = {"civil-code": 124, "civil-procedure": 46, "criminal-procedure": 19}


def require(ok, where):
    if not ok:
        raise ValueError(where)


def unique(pairs):
    d = dict(pairs)
    require(len(d) == len(pairs), "Duplicate JSON key")
    return d


def validate(key, raw):
    law = json.loads(raw, object_pairs_hook=unique)
    n = COUNTS[key]
    require(law["id"] == key and law["title"].strip() and law["totalArticles"] == n, key)
    require(all(s["title"].strip() and s["articles"] for s in law["sections"]), key)
    articles = [a for s in law["sections"] for a in s["articles"]]
    require(len(articles) == n, f"{key} count")
    counts = Counter()
    for pos, a in enumerate(articles, 1):
        where = f"{key} {pos}"
        require(type(a["number"]) is int and a["number"] == pos, f"{where} number")
        t = a["text"].strip()
        require(t and "حجبناه" not in t and not t.startswith("غير واردة في النص"), where)
        require("�" not in t and t.count("(") == t.count(")"), f"{where} encoding or brackets")
        lines = [line.strip() for line in t.splitlines() if line.strip()]
        require(not any(x == y and len(x) > 15 for x, y in zip(lines, lines[1:])), where)
        require(a["status"] in {"سارية", "ملغاة", "يحتاج إلى مطابقة"}, where)
        counts[a["status"]] += 1
        if a["status"] == "يحتاج إلى مطابقة":
            require(a.get("reviewNote", "").strip(), f"{where} missing review note")
        if a["status"] == "ملغاة":
            require(any(note.strip() for note in a["footnotes"]), f"{where} missing repeal note")
    require(counts["ملغاة"] == REPEALED.get(key, 0), f"{key} repealed")
    require(counts["يحتاج إلى مطابقة"] == FLAGS.get(key, 0), f"{key} flags")
    if key == "civil-code":
        require("١٣٥٥ مكرر" in articles[1354]["text"], "Missing 1355 supplement")
        require(articles[511]["text"] != articles[512]["text"], "Duplicated 512/513")
    return law


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sync", action="store_true", help="replace the copies from validated data/")
    parser.add_argument("--apk", type=Path, help="check all law files in this APK")
    args = parser.parse_args()
    expected = {i + ".json" for i in COUNTS}
    require({f.name for f in DATA.glob("*.json")} == expected, "Unexpected law file set")
    files = {key: (DATA / (key + ".json")).read_bytes() for key in COUNTS}
    laws = [validate(k, content) for k, content in files.items()]
    for folder in (ANDROID, WEB / "data"):
        if args.sync:
            folder.mkdir(parents=True, exist_ok=True)
            for k, content in files.items():
                (folder / (k + ".json")).write_bytes(content)
        require({f.name for f in folder.glob("*.json")} == expected, folder)
        for k, content in files.items():
            require((folder / (k + ".json")).read_bytes() == content, f"{folder}/{k}")
    if args.sync:
        subprocess.run([sys.executable, str(WEB / "build-data.py")], check=True)
    bundle = (WEB / "data.js").read_text(encoding="utf-8").strip()
    require(bundle.startswith("window.LAWS=") and bundle.endswith(";"), "Unexpected JS header")
    require(json.loads(bundle[len("window.LAWS="):-1], object_pairs_hook=unique) == laws, "Stale data.js")
    if args.apk:
        with ZipFile(args.apk) as archive:
            assets = [p for p in archive.namelist() if p.startswith("assets/laws/") and p.endswith(".json")]
            require(len(assets) == len(files), "Unexpected packaged files")
            for k, content in files.items():
                require(archive.read(f"assets/laws/{k}.json") == content, f"APK {k}")
    print(f"OK | {len(files)} collections | {sum(COUNTS.values())} entries | "
          f"{sum(REPEALED.values())} repealed | {sum(FLAGS.values())} review")


if __name__ == "__main__":
    main()
