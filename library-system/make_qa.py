# -*- coding: utf-8 -*-
"""生成《代码答辩题目与答案》docx + md。"""
from docx import Document
from docx.shared import Pt, RGBColor
from docx.oxml.ns import qn

MODULES = [
    ("模块一　请求入口与三层结构", [
        {
            "q": "浏览器访问 /books 时，这次请求经过了哪些环节？Tomcat 怎么知道 /books 该交给 BookServlet 处理？",
            "one": "HTTP 请求到 Tomcat → 按 @WebServlet 注解路由到 BookServlet → doGet 校验登录 → showBooks 用 JDBC 查 books 表 → 拼 HTML 返回。",
            "points": [
                "浏览器发出 HTTP GET 请求，到达 Tomcat（Servlet 容器）。",
                "路由靠注解而非 web.xml：web.xml 为空；BookServlet 上是 @WebServlet(urlPatterns = {\"/books\", \"/borrow\"})。Tomcat 启动扫描类时读取注解，注册 URL→Servlet 映射，访问 /books 精确匹配到 BookServlet。",
                "Tomcat 调用 service()，GET 请求分发给 doGet(req, resp)。",
                "doGet 三件事：设响应编码 text/html;charset=UTF-8；登录校验（req.getSession(false) 为 null 或没有 userId → 重定向 login.html）；按 getServletPath() 分流，/books → showBooks。",
                "showBooks：DBUtil.getConnection() 取 JDBC 连接（参数来自 db.properties），Statement 执行 SELECT id, title, author, stock FROM books，拼成 HTML 表格；书名/作者经 HtmlUtil.escape 转义；借阅按钮是 POST 到 /borrow 的隐藏字段表单。",
                "异常只打到服务端日志，页面显示“系统繁忙”。",
            ],
        },
        {
            "q": "未登录用户直接访问 /books 或 /users 会发生什么？代码里怎么判断“已登录”？",
            "one": "没登录就跳回 login.html；/users 还要查 role=admin；用 getSession(false)，不给匿名访客新建会话。",
            "points": [
                "BookServlet / BorrowServlet：HttpSession session = req.getSession(false); 若 session == null 或 session.getAttribute(\"userId\") == null → resp.sendRedirect(req.getContextPath() + \"/login.html\") 并 return。",
                "AdminUserServlet：session == null 或 !\"admin\".equals(session.getAttribute(\"role\")) → 输出“无权限访问，仅管理员可用”的提示页（PageUtil.messagePage）。",
                "用 getSession(false) 而不是 getSession()：没有会话时返回 null，不会给匿名访客新建 Session。",
                "侧边栏对非管理员不显示“用户管理”入口。",
            ],
        },
        {
            "q": "项目分 controller / dao / model / util 四个包，各自负责什么？以借书为例把数据流说一遍。",
            "one": "controller 管流程、dao 管连接、model 管实体、util 管公共；借书 = 事务里的四步。",
            "points": [
                "controller（5 个 Servlet）：接收请求、校验参数/登录态、控制流程——LoginServlet(/login)、LogoutServlet(/logout)、BookServlet(/books, /borrow)、BorrowServlet(/my_borrows, /return, /my_violations)、AdminUserServlet(/users)。",
                "dao：DBUtil 负责数据库连接（读取 db.properties）。",
                "model：实体类 Book（字段 + getter）。",
                "util：HtmlUtil（HTML 转义）、PasswordUtil（密码哈希）、PageUtil（页面骨架、提示页、flash 消息、POST 按钮）。",
                "借书数据流：浏览器 POST /borrow → BookServlet.doPost → handleBorrow。事务内：① 查 users.is_disabled ② COUNT(*) 查该用户是否已借同书未还 ③ UPDATE books SET stock = stock - 1 WHERE id=? AND stock > 0 ④ INSERT borrow_records（due = 今天 + 7 天）→ commit → 重定向 /books，flash 显示应还日期。",
            ],
        },
    ]),
    ("模块二　登录与密码", [
        {
            "q": "用户密码在数据库里是什么形式？LoginServlet 怎么验证用户输入的密码对不对？",
            "one": "密码 = 盐 + SHA-256；matches 重算比对；旧明文登录后自动升级。",
            "points": [
                "不是明文：格式 sha256$<盐hex>$<哈希hex>（16 字节随机盐 + SHA-256），所以 password 列是 VARCHAR(255)。",
                "LoginServlet：PreparedStatement 按 username 查出 password → 交给 PasswordUtil.matches(password, stored)：解析盐，用同样的盐对输入重算 SHA-256，MessageDigest.isEqual 常量时间比较。",
                "兼容历史明文：stored 不以 sha256$ 开头时直接 equals 比较。",
                "登录成功后若 needsRehash(stored) 为真（旧明文），用 PasswordUtil.hash 写回数据库完成自动升级。",
                "用户名不存在与密码错误统一提示“用户名或密码错误”，不暴露账号是否存在。",
            ],
        },
        {
            "q": "登录成功后为什么要先 invalidate 旧 Session 再创建新会话？不换有什么风险？",
            "one": "登录成功先 invalidate 再新建，防会话固定攻击。",
            "points": [
                "防会话固定攻击：攻击者若能预置一个已知 JSESSIONID 并诱使你在这个会话里登录，登录后身份就绑在攻击者已知的会话号上。",
                "代码：HttpSession old = req.getSession(false); if (old != null) old.invalidate(); HttpSession session = req.getSession(true); 再写入 userId / username / role。",
                "旧会话号作废、新会话号重新下发；之后每个页面靠 Session 里的 userId 判断登录态。",
            ],
        },
        {
            "q": "用户名或密码错误时，登录页是怎么“就地”显示提示的？为什么不像最早那样直接输出一段 <h2> 文字？",
            "one": "失败跳 ?error=xxx，登录页 JS 在框内显示对应文案。",
            "points": [
                "LoginServlet 各失败分支：sendRedirect 回 login.html?error=1（密码错）/ error=disabled（停用）/ error=empty（为空）/ error=sys（系统异常）。",
                "login.html 的 JS 用 URLSearchParams 读参数，把对应文案显示在登录框内的 #err 元素中，登录框和输入都保留。",
                "好处：风格统一、不丢上下文；统一“用户名或密码错误”不暴露账号是否存在；不再出现裸白底文字页。",
            ],
        },
    ]),
    ("模块三　借书：事务与并发", [
        {
            "q": "两个用户同时抢最后一本库存为 1 的书，系统会不会超借？BookServlet 是怎么保证的？",
            "one": "stock-1 WHERE stock>0，影响行数 0 就“已借完”，不用先查后改。",
            "points": [
                "不会。条件更新：UPDATE books SET stock = stock - 1 WHERE id = ? AND stock > 0。",
                "数据库对单条 UPDATE 原子执行：谁先把库存扣到 0，后到的那次匹配不到行，executeUpdate() 返回 0。",
                "返回 0 → conn.rollback() + flash 提示“图书已借完”，不写借阅记录。",
                "不用“先 SELECT 库存再 UPDATE”：两个请求会读到同一个旧值，各减 1 造成超借/库存为负（丢失更新）。",
            ],
        },
        {
            "q": "借书整个流程在事务里做了哪些步骤？如果中间某一步抛异常会怎样？",
            "one": "停用 → 重复借 → 条件扣库存 → 写记录，全在一个事务，异常整体回滚。",
            "points": [
                "conn.setAutoCommit(false) 开启事务。",
                "① 查 users.is_disabled：已停用 → rollback + 提示“账号已停用，无法借阅”。",
                "② 查重复：SELECT COUNT(*) FROM borrow_records WHERE user_id=? AND book_id=? AND return_date IS NULL，> 0 → rollback + “您已借阅该书且尚未归还”（同时挡双击重复提交）。",
                "③ 条件 UPDATE 扣库存，影响行数 0 → rollback + “图书已借完”。",
                "④ LocalDate today = LocalDate.now(); LocalDate due = today.plusDays(7); INSERT INTO borrow_records (user_id, book_id, borrow_date, due_date) VALUES (?,?,?,?)。",
                "全部成功才 conn.commit()；catch 中 conn.rollback() 并提示失败，重定向回 /books。原子性：不会出现“扣了库存却没记录”。",
            ],
        },
        {
            "q": "应还日期怎么算的？代码里为什么用 LocalDate 而不是 java.util.Date？",
            "one": "due = today.plusDays(7)；LocalDate 不可变、线程安全。",
            "points": [
                "LocalDate today = LocalDate.now(); LocalDate due = today.plusDays(7); 写入 borrow_records.due_date，借期 7 天。",
                "还书时与当天比较：today.isAfter(due) 判断超期；ChronoUnit.DAYS.between(due, today) 得超期天数。",
                "LocalDate 不可变、线程安全、API 清晰；java.util.Date 可变、月份从 0 开始、线程不安全。",
            ],
        },
    ]),
    ("模块四　还书与违规", [
        {
            "q": "用户双击“归还”或并发提交时，怎么保证同一条借阅记录只归还一次、库存不会多加？",
            "one": "还书 UPDATE ... WHERE return_date IS NULL；影响行数 0 即失败，库存只在成功后 +1。",
            "points": [
                "条件更新：UPDATE borrow_records SET return_date=?, is_overdue=? WHERE id=? AND user_id=? AND return_date IS NULL。",
                "只有未归还的记录才更新；影响行数 0 → rollback + 提示“记录不存在或已归还”。",
                "库存 UPDATE books SET stock = stock + 1 WHERE id=? 只在更新成功后执行。",
                "WHERE 带 user_id → 只能还自己的记录；整段在事务里，记录和库存一致。",
            ],
        },
        {
            "q": "违规次数 +1 和“满 3 次自动停用”是怎么实现的？为什么不拆成两步？",
            "one": "一条 UPDATE 同时 +1 和自动停用，没有中间状态。",
            "points": [
                "一条 SQL：UPDATE users SET violation_count = violation_count + 1, is_disabled = IF(violation_count + 1 >= 3, 1, is_disabled) WHERE id = ?。",
                "单条 UPDATE 原子执行，不存在“次数加了但还没停用”的中间状态；拆两步遇到并发/失败会产生不一致。",
                "之后 SELECT is_disabled 判断是否刚被停用 → 提示“累计违规已达 3 次，账号已被停用”。",
                "登录时 LoginServlet 也读 is_disabled → 停用账号直接拒绝。",
            ],
        },
        {
            "q": "任务书要求“显示未归还书籍超时时长”——页面哪里显示了？超时时长怎么算？",
            "one": "违规页查“未归还且 due_date < 今天”，用 between 算已超时天数。",
            "points": [
                "“我的违规记录”页的“未归还且已超期的图书”表：WHERE br.user_id=? AND br.return_date IS NULL AND br.due_date < ?（今天）。",
                "已超时时长 = ChronoUnit.DAYS.between(due_date, LocalDate.now())，每天实时变化。",
                "“已归还的超期记录（历史违规）”表：is_overdue = 1，超期天数 = between(due, return)。",
                "“我的借阅”页状态列也实时显示“已超期 N 天 / 即将到期（剩 N 天）”。",
            ],
        },
        {
            "q": "今天刚好是应还日期，算不算超期？代码怎么判断的？",
            "one": "isAfter 是严格大于，当天不算超期。",
            "points": [
                "不算。判断是 today.isAfter(due)：只有严格晚于应还日期才 overdue = 1；当天归还 overdue = 0，不记违规。",
                "页面“今天到期”单独用橙色徽章显示，不算超期。",
            ],
        },
    ]),
    ("模块五　用户管理与权限", [
        {
            "q": "普通用户自己敲地址访问 /users 会怎样？代码在哪里拦的？管理员能删除自己吗？",
            "one": "/users 先查 role=admin；不能删自己；自己那行不显示删除按钮。",
            "points": [
                "AdminUserServlet 的 doGet / doPost 开头：session == null || !\"admin\".equals(session.getAttribute(\"role\")) → 输出“无权限访问，仅管理员可用”提示页。",
                "侧边栏对非管理员不显示“用户管理”入口（PageUtil.head 里判断 role）。",
                "管理员列表里自己的那行不渲染“删除”按钮；后端 deleteUser 还有 if (id == currentUserId) → “不能删除自己”。",
            ],
        },
        {
            "q": "修改用户时为什么密码框是空的、留空表示不修改？这跟密码存储方式有什么关系？",
            "one": "密码哈希不可逆、不回显；留空不改，新密码先 hash 再存。",
            "points": [
                "密码是哈希存储、不可逆，不能回显明文；页面只给一个空密码框 + placeholder“留空则不修改”。",
                "updateUser：isBlank(password) → 走不含 password 列的 UPDATE；否则 PasswordUtil.hash(password) 后更新。",
                "这样旧的密码不会出现在 HTML 源码里。",
            ],
        },
        {
            "q": "删除用户时做了哪些保护？为什么先删借阅记录再删用户，还要放在事务里？",
            "one": "不能删自己、不能删有未还书的用户；先删记录再删用户，事务保证一致。",
            "points": [
                "保护 1：不能删自己；保护 2：有未归还图书（return_date IS NULL）的用户不能删。",
                "先 DELETE FROM borrow_records WHERE user_id=?，再 DELETE FROM users WHERE id=?。",
                "borrow_records 的外键指向 users：先删子记录，避免外键约束报错/留下孤儿数据。",
                "放在事务里：两条 DELETE 要么都成功、要么都回滚。",
            ],
        },
    ]),
    ("模块六　公共组件、安全与配置", [
        {
            "q": "XSS 在这个项目里是怎么防的？如果书名写成 <script>alert(1)</script> 会怎样？",
            "one": "输出前 HtmlUtil.escape，尖括号变实体，脚本只显示不执行。",
            "points": [
                "HtmlUtil.escape 把 < > & \" ' 转成 HTML 实体。",
                "所有从数据库输出到页面的内容（书名、作者、用户名、flash 文本等）都先转义。",
                "浏览器把 &lt;script&gt; 当文本显示，不执行 → 存储型 XSS 被挡住。",
                "不转义的话，书名会被原样拼进 HTML，别人打开图书列表就执行脚本。",
            ],
        },
        {
            "q": "为什么借书、还书、删除用户都用 POST 表单提交，而不是 <a href> 链接？",
            "one": "写操作 POST + 确认 + 置灰；GET 只查询，/borrow、/return 的 GET 直接重定向。",
            "points": [
                "读用 GET、写用 POST。GET 会被浏览器预取、刷新重复提交、或被第三方页面跨站触发（CSRF），写操作放 GET 会误触发。",
                "POST 表单提交 + confirm 确认 + 提交后按钮置灰防连点（PageUtil.postButton）。",
                "GET 访问 /borrow、/return 一律重定向回列表页，不执行写操作。",
            ],
        },
        {
            "q": "数据库连接参数写在哪？换一台机器、MySQL 密码改了要改哪里？",
            "one": "配置在 db.properties，DBUtil 静态块读取，改文件不动代码。",
            "points": [
                "src/main/resources/db.properties：jdbc.url / jdbc.user / jdbc.password。",
                "DBUtil 静态块读取（getResourceAsStream），再 DriverManager.getConnection；JDBC 4 驱动自动注册，无需 Class.forName。",
                "只改配置文件，不动 Java 源码；打包后 resources 进入 WEB-INF/classes。",
            ],
        },
    ]),
]

EXTRAS = [
    ("数据量涨十倍会怎样？哪里先扛不住？",
     "图书/用户列表没有分页，一次查询全部；可加 LIMIT 分页与索引；每次请求新建数据库连接，可用连接池（HikariCP）。"),
    ("为什么不用连接池？",
     "目前课程设计规模小、每次 DBUtil.getConnection() 新建连接，简单直观；生产环境应换成连接池。"),
    ("密码为什么不用 BCrypt？",
     "课程设计范围内用 SHA-256 + 随机盐演示哈希与盐的原理；BCrypt 这类慢哈希抗暴力破解更好，是改进方向。"),
    ("如果 MySQL 挂了会怎样？",
     "DAO 抛异常 → Servlet 的 catch 记录日志、页面返回“系统繁忙，请稍后重试”，不会把堆栈暴露给浏览器。"),
    ("代码怎么体现“不让别人替我还书/借书”？",
     "所有借阅记录查询和更新都带 user_id 条件（如 WHERE id=? AND user_id=?），只能操作自己的记录。"),
]

# ---------- 生成 docx ----------
doc = Document()
style = doc.styles["Normal"]
style.font.name = "微软雅黑"
style.font.size = Pt(10.5)
style.element.rPr.rFonts.set(qn("w:eastAsia"), "微软雅黑")

doc.add_heading("图书借阅系统 · 代码答辩题目与答案", level=0)
doc.add_paragraph("共 6 组 19 题 + 5 个延伸追问。建议用法：先看每题下的“速记”自测，卡住了再对照要点答案。")

qno = 0
for mname, items in MODULES:
    doc.add_heading(mname, level=1)
    for it in items:
        qno += 1
        p = doc.add_paragraph()
        r = p.add_run(f"Q{qno}. {it['q']}")
        r.bold = True
        for pt in it["points"]:
            doc.add_paragraph(pt, style="List Bullet")
        sp = doc.add_paragraph()
        sr = sp.add_run("速记：" + it["one"])
        sr.italic = True
        sr.font.color.rgb = RGBColor(0x2F, 0x54, 0xEB)

doc.add_heading("附：可能的延伸追问", level=1)
for q, a in EXTRAS:
    p = doc.add_paragraph()
    r = p.add_run("问：" + q)
    r.bold = True
    doc.add_paragraph("答：" + a)

doc.save(r"E:\ProjectPractice\library-system\答辩题目与答案.docx")

# ---------- 生成 md ----------
lines = ["# 图书借阅系统 · 代码答辩题目与答案", "",
         "共 6 组 19 题 + 5 个延伸追问。先看每题下的“速记”自测，卡住了再对照要点答案。", ""]
qno = 0
for mname, items in MODULES:
    lines.append(f"## {mname}")
    lines.append("")
    for it in items:
        qno += 1
        lines.append(f"**Q{qno}. {it['q']}**")
        lines.append("")
        for pt in it["points"]:
            lines.append(f"- {pt}")
        lines.append(f"- **速记**：{it['one']}")
        lines.append("")
lines.append("## 附：可能的延伸追问")
lines.append("")
for q, a in EXTRAS:
    lines.append(f"**问：{q}**")
    lines.append("")
    lines.append(f"答：{a}")
    lines.append("")
with open(r"E:\ProjectPractice\library-system\答辩题目与答案.md", "w", encoding="utf-8") as f:
    f.write("\n".join(lines))

# ---------- 校验 ----------
from docx import Document as D2
d = D2(r"E:\ProjectPractice\library-system\答辩题目与答案.docx")
texts = [p.text for p in d.paragraphs]
print("paragraphs:", len(texts))
print("has 19 questions:", sum(1 for t in texts if t.startswith("Q")))
print("has extras:", sum(1 for t in texts if t.startswith("问：")))
print("last:", texts[-1][:40])
