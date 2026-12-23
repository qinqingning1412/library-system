# -*- coding: utf-8 -*-
"""把报告 docx 与当前代码对齐的 6+ 处定点修改。保留原有格式，仅改动必要的 run。"""
import sys
from docx import Document

path = sys.argv[1]
doc = Document(path)
changes = []


def replace_in_paragraph(p, old, new):
    """先尝试单 run 内替换；不行则整段折叠到首个 run 再替换。"""
    for r in p.runs:
        if old in r.text:
            r.text = r.text.replace(old, new, 1)
            return True
    full = "".join(r.text for r in p.runs)
    if old in full and p.runs:
        p.runs[0].text = full.replace(old, new, 1)
        for r in p.runs[1:]:
            r.text = ""
        return True
    return False


def append_to_paragraph(p, suffix):
    if p.runs:
        p.runs[-1].text = p.runs[-1].text + suffix
        return True
    return False


# ---------- 1. 表1 password VARCHAR(50) -> VARCHAR(255) ----------
t0 = doc.tables[0]
for row in t0.rows:
    if row.cells[0].text.strip() == "password":
        cell = row.cells[1]
        ok = False
        for p in cell.paragraphs:
            if replace_in_paragraph(p, "VARCHAR(50)", "VARCHAR(255)"):
                ok = True
                break
        changes.append(("表1 password 列类型", "VARCHAR(50) -> VARCHAR(255)", ok))

# ---------- 2. 五、总结"密码明文存储"过时 ----------
for p in doc.paragraphs:
    if "密码目前明文存储" in p.text:
        ok = replace_in_paragraph(
            p,
            "密码目前明文存储，后续可改为 BCrypt 加密",
            "密码已采用 SHA-256 加盐哈希存储（登录时自动把历史明文升级为哈希），后续可进一步改为 BCrypt 等专用算法加密",
        )
        changes.append(("五、总结 密码描述", "明文存储 -> SHA-256+盐哈希存储", ok))
        break

# ---------- 3. 3.5 违规记录补"未归还且已超期"清单；1.2 第4条同步 ----------
for p in doc.paragraphs:
    if p.text.strip().startswith("违规页面先查询"):
        ok = append_to_paragraph(
            p,
            "此外，页面还列出“未归还且已超期的图书”清单，实时显示每本书的已超时时长"
            "（应还日期距今天的天数），对应任务书“显示未归还书籍超时时长”的要求。",
        )
        changes.append(("3.5 违规记录补未归还超期清单", "追加一句", ok))
        break

for p in doc.paragraphs:
    if "4.我的违规记录" in p.text:
        ok = replace_in_paragraph(
            p,
            "并在违规记录页面显示超期天数。",
            "并在违规记录页面显示超期天数；对尚未归还但已超期的图书，违规记录页面同时显示其超时时长。",
        )
        changes.append(("1.2 第4条 补超时时长", "追加表述", ok))
        break

# ---------- 4. 图编号重复：图3 出现两次，顺延图4~图8 ----------
caption_map = {
    "图7 删除用户后的用户管理界面": "图8 删除用户后的用户管理界面",
    "图6 删除用户操作": "图7 删除用户操作",
    "图5 用户管理界面": "图6 用户管理界面",
    "图4 我的违规记录界面": "图5 我的违规记录界面",
    "图3 图书列表界面-归还操作": "图4 图书列表界面-归还操作",
}
for p in doc.paragraphs:
    key = p.text.strip()
    if key in caption_map:
        new_text = caption_map[key]
        if p.runs:
            p.runs[0].text = new_text
            for r in p.runs[1:]:
                r.text = ""
            changes.append((f"图题 {key}", f"-> {new_text}", True))
        else:
            changes.append((f"图题 {key}", f"-> {new_text}", False))

# ---------- 5. 表2 stock 默认值与 sql/init.sql 统一为“默认 1” ----------
# （init.sql 另行同步修改，报告保持“默认 1”不动，仅记录）
changes.append(("表2 stock 默认值", "报告=默认1 保持；sql/init.sql 同步改为默认1", True))

# ---------- 6. 3.1 DBUtil / 3.2 登录描述对齐现状 ----------
for p in doc.paragraphs:
    if "DBUtil负责获取数据库连接" in p.text:
        ok = replace_in_paragraph(
            p,
            "，避免连接泄漏。：",
            "，避免连接泄漏。数据库连接参数从 classpath 下的 db.properties 配置文件读取，"
            "便于在不同部署环境下切换数据库配置。",
        )
        changes.append(("3.1 DBUtil 补配置外置", "追加 db.properties 说明并修多余冒号", ok))
        break

LOGIN_OLD = (
    "LoginServlet 接收表单提交的用户名和密码，使用 PreparedStatement 查询 users 表。"
    "若查询到用户，先判断is_disabled是否为1：若已停用，直接输出“账号已停用”；"
    "若正常，则将userId、username、role存入Session，并重定向到/books。若用户名或密码错误，返回登录页。"
)
LOGIN_NEW = (
    "LoginServlet 接收表单提交的用户名和密码，先按用户名用 PreparedStatement 查询 users 表，"
    "再在 Java 侧用 PasswordUtil 校验密码（密码以 SHA-256 加盐哈希存储，兼容历史明文并在登录成功后"
    "自动升级为哈希）。用户名或密码错误时统一提示“用户名或密码错误”。校验通过后判断 is_disabled："
    "若已停用，提示“账号已停用”；若正常，则废弃旧会话、创建新 Session（防止会话固定攻击），"
    "将 userId、username、role 存入 Session，并重定向到 /books。"
)
for p in doc.paragraphs:
    if p.text.strip().startswith("LoginServlet"):
        ok = replace_in_paragraph(p, LOGIN_OLD, LOGIN_NEW)
        changes.append(("3.2 登录描述对齐实现", "哈希校验/会话固定防护", ok))
        break

# ---------- 附带：2.2 项目结构补 util 包；3.6 用户管理补细节 ----------
for p in doc.paragraphs:
    if "webapp 存放静态页面和样式" in p.text:
        ok = replace_in_paragraph(
            p,
            "webapp 存放静态页面和样式。",
            "webapp 存放静态页面和样式；util 包存放 HtmlUtil（HTML 转义，防 XSS）、"
            "PasswordUtil（密码哈希）、PageUtil（页面公共结构与 POST 按钮）等工具类。",
        )
        changes.append(("2.2 项目结构补 util 包", "追加一句", ok))
        break

for p in doc.paragraphs:
    if "增加用户使用 INSERT" in p.text:
        ok = replace_in_paragraph(
            p,
            "并禁止删除当前登录管理员自己。",
            "并禁止删除当前登录管理员自己，还有未归还图书的用户也禁止删除；"
            "用户密码以哈希方式存储，修改用户时密码留空表示不修改原密码。",
        )
        changes.append(("3.6 用户管理补细节", "删用户守卫/密码哈希", ok))
        break

doc.save(path)

print("=== 变更清单 ===")
all_ok = True
for name, desc, ok in changes:
    print(f"[{'OK' if ok else 'FAIL'}] {name}: {desc}")
    all_ok = all_ok and ok

# ---------- 重新打开校验 ----------
doc2 = Document(path)
full_text = "\n".join(p.text for p in doc2.paragraphs)
table_text = "\n".join(c.text for t in doc2.tables for r in t.rows for c in r.cells)
checks = {
    "password 列已是 255": "VARCHAR(255)" in table_text,
    "旧 VARCHAR(50) 已移除": "VARCHAR(50)" not in table_text,
    "明文存储表述已移除": "密码目前明文存储" not in full_text,
    "已写哈希存储": "SHA-256 加盐哈希存储" in full_text,
    "3.5 未归还超期清单": "未归还且已超期的图书" in full_text,
    "图题无重复图3": full_text.count("图3 图书列表界面") == 1 and "图8 删除用户后的用户管理界面" in full_text,
    "db.properties 说明": "db.properties" in full_text,
    "会话固定防护": "会话固定" in full_text,
    "util 包说明": "util 包存放" in full_text,
    "删用户守卫": "还有未归还图书的用户也禁止删除" in full_text,
}
print("=== 保存后校验 ===")
for k, v in checks.items():
    print(f"[{'OK' if v else 'FAIL'}] {k}")
    all_ok = all_ok and v

print("RESULT:", "ALL PASS" if all_ok else "HAS FAILURES")
sys.exit(0 if all_ok else 1)
