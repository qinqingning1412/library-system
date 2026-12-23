# -*- coding: utf-8 -*-
"""导出报告模板全文到 UTF-8 文本，便于核对。"""
import sys
from docx import Document

doc = Document(sys.argv[1])
out = []
for i, p in enumerate(doc.paragraphs):
    if p.text.strip():
        out.append(f"[{i}] {p.text}")
out.append("\n===== TABLES =====")
for ti, t in enumerate(doc.tables):
    out.append(f"\n--- table {ti} ---")
    for r in t.rows:
        out.append(" | ".join(c.text.strip().replace("\n", " ") for c in r.cells))

with open(sys.argv[2], "w", encoding="utf-8") as f:
    f.write("\n".join(out))
print("written:", sys.argv[2])
