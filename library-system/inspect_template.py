# -*- coding: utf-8 -*-
"""解析课程设计报告模板的结构：段落（样式+文本）与表格概况。"""
import sys
from docx import Document

path = sys.argv[1]
doc = Document(path)

print("=== paragraphs ===")
for i, p in enumerate(doc.paragraphs):
    text = p.text.strip()
    if not text:
        continue
    style = p.style.name if p.style else ""
    print(f"[{i}] ({style}) {text[:80]}")

print("=== tables ===")
for ti, t in enumerate(doc.tables):
    print(f"table {ti}: {len(t.rows)} rows x {len(t.columns)} cols")
    for r in t.rows[:6]:
        cells = [c.text.strip().replace("\n", " ")[:25] for c in r.cells]
        print("   | " + " | ".join(cells))
