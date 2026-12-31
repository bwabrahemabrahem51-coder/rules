#!/usr/bin/env python3
"""يولّد data.js من website/data/*.json حتى يعمل الموقع من file:// بلا fetch.
شغّله بعد أي تحديث للبيانات: python3 build-data.py"""
import json, pathlib
here = pathlib.Path(__file__).parent
order = ["constitution", "civil-code", "penal-code", "civil-procedure",
         "criminal-procedure", "personal-status", "jaafari-code"]
laws = [json.loads((here / "data" / f"{i}.json").read_text(encoding="utf-8")) for i in order]
# Keep all text, status notes and introductions byte-for-byte equivalent after decoding.
out = "window.LAWS=" + json.dumps(laws, ensure_ascii=False, separators=(",", ":")) + ";\n"
(here / "data.js").write_text(out, encoding="utf-8")
for l in laws:
    n = sum(len(s["articles"]) for s in l["sections"])
    print(l["id"], n, "articles")
print("data.js bytes:", len(out.encode("utf-8")))
