package com.library.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.io.PrintWriter;

/**
 * 页面公共骨架：左侧边栏（品牌 + 导航 + 用户区）+ 右主内容区。
 * 各 Servlet 只需 head(...) 输出骨架和侧边栏，再往 main 里写卡片内容，最后 foot() 收尾。
 * 同时提供统一提示页、一次性反馈消息（flash）、写操作 POST 按钮。
 */
public final class PageUtil {

    private PageUtil() {
    }

    /**
     * 输出页面骨架：head、左侧边栏（登录后）、打开主内容区。
     * session 为 null 或未登录时不渲染侧边栏（如登录前的提示页）。
     */
    public static void head(PrintWriter out, HttpServletRequest req, HttpSession session, String title) {
        out.println("<!DOCTYPE html><html lang='zh-CN'><head><meta charset='UTF-8'>");
        out.println("<meta name='viewport' content='width=device-width, initial-scale=1'>");
        out.println("<title>" + HtmlUtil.escape(title) + " - 图书借阅系统</title>");
        out.println("<link rel='stylesheet' href='css/style.css'></head><body>");

        boolean loggedIn = session != null && session.getAttribute("userId") != null;
        if (!loggedIn) {
            out.println("<div class='main' style='max-width:720px;margin:0 auto;'>");
            return;
        }

        String path = req.getServletPath();
        out.println("<div class='layout'>");
        // ---- 侧边栏 ----
        out.println("<aside class='sidebar'>");
        out.println("<div class='brand'>图书借阅系统</div>");
        out.println("<nav class='side-nav'>");
        navLink(out, "books", "图书列表", "/books".equals(path) || "/borrow".equals(path));
        navLink(out, "my_borrows", "我的借阅", "/my_borrows".equals(path) || "/return".equals(path));
        navLink(out, "my_violations", "我的违规记录", "/my_violations".equals(path));
        if ("admin".equals(session.getAttribute("role"))) {
            navLink(out, "users", "用户管理", "/users".equals(path));
        }
        out.println("</nav>");
        out.println("<div class='side-user'>欢迎，" + HtmlUtil.escape((String) session.getAttribute("username"))
                + "<a href='logout'>退出</a></div>");
        out.println("</aside>");
        // ---- 主内容区（由各 Servlet 填充） ----
        out.println("<main class='main'>");
    }

    private static void navLink(PrintWriter out, String href, String label, boolean active) {
        out.println("<a href='" + href + "'" + (active ? " class='active'" : "") + ">" + label + "</a>");
    }

    /**
     * 写入一次性反馈消息（flash）：下一次页面渲染后自动清除。
     * 借阅/归还/用户操作后重定向回列表时用它显示成功/失败横幅。
     */
    public static void flashSet(HttpSession session, String type, String message) {
        session.setAttribute("flashType", type);
        session.setAttribute("flashMsg", message);
    }

    /** 渲染并清除一次性反馈消息横幅（success 绿色 / 其他红色）。 */
    public static void flashBanner(PrintWriter out, HttpSession session) {
        if (session == null) {
            return;
        }
        Object msg = session.getAttribute("flashMsg");
        if (msg != null) {
            boolean ok = "success".equals(session.getAttribute("flashType"));
            out.println("<div class='flash " + (ok ? "flash-success" : "flash-error") + "'>"
                    + HtmlUtil.escape((String) msg) + "</div>");
            session.removeAttribute("flashType");
            session.removeAttribute("flashMsg");
        }
    }

    /** 收尾：关闭主内容区/布局，输出页脚。 */
    public static void foot(PrintWriter out) {
        out.println("<div class='footer'>图书借阅系统 </div>");
        out.println("</main></div></body></html>");
    }

    /**
     * 统一提示页：替代裸 &lt;h2&gt; 文字页，带骨架、侧边栏和返回按钮。
     * message 按纯文本处理（内部转义）。
     */
    public static void messagePage(PrintWriter out, HttpServletRequest req, HttpSession session,
                                   String message, String backHref, String backLabel) {
        head(out, req, session, "提示");
        out.println("<div class='card'><div class='msg-page'>");
        out.println("<p class='msg-text'>" + HtmlUtil.escape(message) + "</p>");
        out.println("<p><a class='btn' href='" + HtmlUtil.escape(backHref) + "'>"
                + HtmlUtil.escape(backLabel) + "</a></p>");
        out.println("</div></div>");
        foot(out);
    }

    /**
     * 输出一个带隐藏字段的 POST 表单按钮（写操作一律走 POST，收窄 CSRF 面）。
     * 提交后按钮自动置灰显示“提交中…”，防止重复点击；confirmTip 非空时弹确认框。
     */
    public static void postButton(PrintWriter out, String action, String paramName, String paramValue,
                                  String label, String confirmTip, String cssClass) {
        out.println("<form method='post' action='" + action + "' style='display:inline' "
                + "onsubmit=\"var b=this.querySelector('button'); b.disabled=true; b.textContent='提交中…';\">");
        out.println("<input type='hidden' name='" + paramName + "' value='" + HtmlUtil.escape(paramValue) + "'>");
        if (confirmTip != null && !confirmTip.isEmpty()) {
            out.println("<button type='submit' class='" + cssClass + "' onclick=\"return confirm('"
                    + HtmlUtil.escape(confirmTip) + "')\">" + HtmlUtil.escape(label) + "</button>");
        } else {
            out.println("<button type='submit' class='" + cssClass + "'>" + HtmlUtil.escape(label) + "</button>");
        }
        out.println("</form>");
    }
}
