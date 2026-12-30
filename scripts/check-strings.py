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


# --- الثاني: كل نص فيه موضع (%1$d أو %1$s ...) يجب أن يُستدعى بوسيط ---
# getString بلا وسائط لا ينسّق شيئاً، فيرى المستخدم "%1$d" كما هي.
import re

SRC = Path(__file__).resolve().parent.parent / "app/src/main/java"
kotlin = ""
for f in SRC.rglob("*.kt"):
    kotlin += f.read_text(encoding="utf-8")

PH = re.compile(r"%(\d+\$)?[sdf]")
# تُقرأ كقالب ثم تُنسَّق في موضع الاستدعاء (template.format(...)) — لا وسيط عند القراءة
ALLOW_FMT = {
    "details_comment_failed",
    "details_report_failed",
    "details_share_text",
    "details_trailer_suffix",
}
unfilled = []
for d in sorted(RES.glob("values*")):
    f = d / "strings.xml"
    if not f.exists():
        continue
    for e in ET.parse(f).getroot():
        if e.tag != "string":
            continue
        name = e.get("name") or ""
        if not PH.search(e.text or ""):
            continue
        if name in ALLOW_FMT:
            continue
        calls = re.findall(r"R\.string\." + re.escape(name) + r"\b(\s*,)?", kotlin)
        if not calls:
            continue
        if not any(c for c in calls):
            unfilled.append(f"{d.name}/{name}")

if unfilled:
    print("نصوص فيها موضع ولا يُمرَّر لها وسيط في أي موضع استدعاء:")
    for u in sorted(set(unfilled)):
        print("  " + u)
    sys.exit(1)
print("check-strings: placeholders ok")
