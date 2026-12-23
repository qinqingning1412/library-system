# -*- coding: utf-8 -*-
"""报告同步：导航栏 -> 侧边栏导航（界面改版后表述一致）。"""
from docx import Document

path = r'E:\ProjectPractice\library-system\报告模板.docx'
doc = Document(path)
done = False
for p in doc.paragraphs:
    if '输出导航栏、卡片容器和样式' in p.text:
        for r in p.runs:
            if '输出导航栏、卡片容器和样式' in r.text:
                r.text = r.text.replace('输出导航栏、卡片容器和样式', '输出侧边栏导航、卡片容器和样式')
                done = True
                break
        if not done and p.runs:
            full = ''.join(r.text for r in p.runs)
            p.runs[0].text = full.replace('输出导航栏、卡片容器和样式', '输出侧边栏导航、卡片容器和样式')
            for r in p.runs[1:]:
                r.text = ''
            done = True
        break
doc.save(path)
doc2 = Document(path)
full = '\n'.join(x.text for x in doc2.paragraphs)
print('changed:', done)
print('verify:', '输出侧边栏导航、卡片容器和样式' in full)
