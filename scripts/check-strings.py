#!/usr/bin/env python3
"""يفشل إذا كانت أي قيمة نصية أقصر من ثلاثة أحرف.

قيمة من حرف واحد تصبح زراً بحرف واحد، وaapt يقبلها والبناء ينجح.
حدث فعلاً: 73 مفتاحاً كُتبت بحرف واحد ومرّت خضراء.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ALLOW = {"common_no", "pp_done", "comments_reply"}
RES = Path(__file__).resolve().parent.parent / "app/src/main/res"

bad = []
for d in sorted(RES.glob("values*")):
    f = d / "strings.xml"
    if not f.exists():
        continue
    for e in ET.parse(f).getroot():
        if e.tag not in ("string", "plurals"):
            continue
        name = e.get("name") or ""
        if name in ALLOW:
            continue
        values = [e.text or ""] if e.tag == "string" else [(i.text or "") for i in e]
        for v in values:
            if len(v.strip()) < 3:
                bad.append(f"{d.name}/{name} = {v!r}")

if bad:
    print("قيم موارد أقصر من ثلاثة أحرف:")
    for b in bad:
        print("  " + b)
    sys.exit(1)
print("check-strings: ok")
