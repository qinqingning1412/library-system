package com.library.controller;

import com.library.dao.DBUtil;
import com.library.util.HtmlUtil;
import com.library.util.PageUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@WebServlet(urlPatterns = {"/my_borrows", "/return", "/my_violations"})
public class BorrowServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            resp.sendRedirect(req.getContextPath() + "/login.html");
            return;
        }
        int userId = (int) session.getAttribute("userId");
        String path = req.getServletPath();

        if ("/return".equals(path)) {
            // 写操作不走 GET：旧链接/浏览器预取不允许直接还书
            resp.sendRedirect(req.getContextPath() + "/my_borrows");
        } else if ("/my_violations".equals(path)) {
            showViolations(req, resp, userId);
        } else {
            showMyBorrows(req, resp, userId);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");
        req.setCharacterEncoding("UTF-8");

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            resp.sendRedirect(req.getContextPath() + "/login.html");
            return;
        }
        int userId = (int) session.getAttribute("userId");

        if ("/return".equals(req.getServletPath())) {
            handleReturn(req, resp, session, userId);
        } else {
            resp.sendRedirect(req.getContextPath() + "/my_borrows");
        }
    }

    // 我的借阅：状态三色（绿=在借、橙=即将到期、红=已超期）
    private void showMyBorrows(HttpServletRequest req, HttpServletResponse resp, int userId) throws IOException {
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession();

        PageUtil.head(out, req, session, "我的借阅");
        PageUtil.flashBanner(out, session);   // 归还结果反馈横幅

        out.println("<div class='card'><h2>我的借阅（未归还）</h2>");
        out.println("<div class='table-wrap'><table>");
        out.println("<tr><th>书名</th><th>借书日期</th><th>应还日期</th><th>状态</th><th>操作</th></tr>");

        LocalDate today = LocalDate.now();
        int rows = 0;
        try (Connection conn = DBUtil.getConnection()) {
            String sql = "SELECT br.id, b.title, br.borrow_date, br.due_date "
                    + "FROM borrow_records br JOIN books b ON br.book_id=b.id "
                    + "WHERE br.user_id=? AND br.return_date IS NULL";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows++;
                        String title = rs.getString("title");
                        LocalDate due = rs.getDate("due_date").toLocalDate();
                        long left = ChronoUnit.DAYS.between(today, due);
                        out.println("<tr><td>" + HtmlUtil.escape(title) + "</td><td>"
                                + rs.getDate("borrow_date") + "</td><td>" + rs.getDate("due_date") + "</td><td>");
                        if (left < 0) {
                            out.println("<span class='badge badge-red'>已超期 " + (-left) + " 天</span>");
                        } else if (left == 0) {
                            out.println("<span class='badge badge-orange'>今天到期</span>");
                        } else if (left <= 3) {
                            out.println("<span class='badge badge-orange'>即将到期（剩 " + left + " 天）</span>");
                        } else {
                            out.println("<span class='badge badge-green'>在借（剩 " + left + " 天）</span>");
                        }
                        out.println("</td><td>");
                        // 归还确认带书名，防误触
                        PageUtil.postButton(out, "return", "recordId", String.valueOf(rs.getInt("id")),
                                "归还", "确定归还《" + title + "》吗？", "btn btn-sm");
                        out.println("</td></tr>");
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            out.println("<tr class='empty-row'><td colspan='5'>加载失败，请稍后重试。</td></tr>");
        }
        if (rows == 0) {
            out.println("<tr class='empty-row'><td colspan='5'>暂无在借图书，去<a href='books'>图书列表</a>看看吧。</td></tr>");
        }
        out.println("</table></div></div>");
        PageUtil.foot(out);
    }

    // 还书 + 违规判断：条件更新 + 事务，杜绝重复归还导致库存虚增；结果用 flash 反馈
    private void handleReturn(HttpServletRequest req, HttpServletResponse resp,
                              HttpSession session, int userId) throws IOException {
        Integer recordId = parseInt(req.getParameter("recordId"));
        if (recordId == null) {
            PageUtil.flashSet(session, "error", "参数错误。");
            resp.sendRedirect(req.getContextPath() + "/my_borrows");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                LocalDate today = LocalDate.now();
                int bookId;
                int overdue;
                long overdueDays = 0;
                // 先取出应还日期（必须是本人的、未归还的记录）
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT book_id, due_date FROM borrow_records "
                                + "WHERE id=? AND user_id=? AND return_date IS NULL")) {
                    ps.setInt(1, recordId);
                    ps.setInt(2, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            PageUtil.flashSet(session, "error", "记录不存在或已归还。");
                            resp.sendRedirect(req.getContextPath() + "/my_borrows");
                            return;
                        }
                        bookId = rs.getInt("book_id");
                        LocalDate due = rs.getDate("due_date").toLocalDate();
                        overdue = today.isAfter(due) ? 1 : 0;
                        if (overdue == 1) {
                            overdueDays = ChronoUnit.DAYS.between(due, today);
                        }
                    }
                }

                // 条件更新：只有“还没归还”的记录才会被更新，重复提交/并发直接失效
                int updated;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE borrow_records SET return_date=?, is_overdue=? "
                                + "WHERE id=? AND user_id=? AND return_date IS NULL")) {
                    ps.setDate(1, Date.valueOf(today));
                    ps.setInt(2, overdue);
                    ps.setInt(3, recordId);
                    ps.setInt(4, userId);
                    updated = ps.executeUpdate();
                }
                if (updated == 0) {
                    conn.rollback();
                    PageUtil.flashSet(session, "error", "记录不存在或已归还。");
                    resp.sendRedirect(req.getContextPath() + "/my_borrows");
                    return;
                }

                // 恢复库存
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE books SET stock = stock + 1 WHERE id=?")) {
                    ps.setInt(1, bookId);
                    ps.executeUpdate();
                }

                // 超期记违规一次；达到 3 次在同一句 SQL 里停用，避免两步不一致
                boolean disabledNow = false;
                if (overdue == 1) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET violation_count = violation_count + 1, "
                                    + "is_disabled = IF(violation_count + 1 >= 3, 1, is_disabled) WHERE id=?")) {
                        ps.setInt(1, userId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT is_disabled FROM users WHERE id=?")) {
                        ps.setInt(1, userId);
                        try (ResultSet rs = ps.executeQuery()) {
                            disabledNow = rs.next() && rs.getInt("is_disabled") == 1;
                        }
                    }
                }

                conn.commit();
                if (disabledNow) {
                    PageUtil.flashSet(session, "error",
                            "本次归还超期 " + overdueDays + " 天，累计违规已达 3 次，账号已被停用。");
                } else if (overdue == 1) {
                    PageUtil.flashSet(session, "error",
                            "归还成功：本次超期 " + overdueDays + " 天，记违规 1 次。");
                } else {
                    PageUtil.flashSet(session, "success", "归还成功。");
                }
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        } catch (Exception e) {
            e.printStackTrace();
            PageUtil.flashSet(session, "error", "还书失败，请稍后重试。");
        }
        resp.sendRedirect(req.getContextPath() + "/my_borrows");
    }

    // 我的违规记录：违规次数进度块 + 规则说明 + 未归还超期清单 + 历史违规
    private void showViolations(HttpServletRequest req, HttpServletResponse resp, int userId) throws IOException {
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession();

        PageUtil.head(out, req, session, "我的违规记录");

        out.println("<div class='card'><h2>我的违规记录</h2>");
        // 规则说明：让用户不用猜规则
        out.println("<div class='rule-tip'>规则：超过 7 天归还图书记违规 1 次；"
                + "累计违规 3 次后账号将被停用，停用后无法借书和登录。</div>");

        try (Connection conn = DBUtil.getConnection()) {
            int count = 0;
            boolean disabled = false;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT violation_count, is_disabled FROM users WHERE id=?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        count = rs.getInt("violation_count");
                        disabled = rs.getInt("is_disabled") == 1;
                    }
                }
            }
            // 违规次数进度块（满 3 格 = 停用）
            out.println("<p>累计违规次数：<b style='color:#ff4d4f;'>" + count + " / 3</b></p>");
            out.println("<div class='progress'>");
            for (int i = 1; i <= 3; i++) {
                out.println("<span class='" + (i <= count ? "on" : "") + "'></span>");
            }
            out.println("</div>");
            if (disabled) {
                out.println("<div class='flash flash-error'>账号已停用（违规累计 3 次），请联系管理员。</div>");
            }

            // 未归还且已超期的图书：超时时长随时间持续累加（任务书要求展示未归还书籍超时时长）
            LocalDate today = LocalDate.now();
            out.println("<h3>未归还且已超期的图书</h3>");
            out.println("<div class='table-wrap'><table>");
            out.println("<tr><th>书名</th><th>借书日期</th><th>应还日期</th><th>已超时时长</th></tr>");
            String sqlUnreturned = "SELECT br.borrow_date, br.due_date, b.title FROM borrow_records br "
                    + "JOIN books b ON br.book_id=b.id "
                    + "WHERE br.user_id=? AND br.return_date IS NULL AND br.due_date < ?";
            boolean anyUnreturned = false;
            try (PreparedStatement ps = conn.prepareStatement(sqlUnreturned)) {
                ps.setInt(1, userId);
                ps.setDate(2, Date.valueOf(today));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        anyUnreturned = true;
                        LocalDate due = rs.getDate("due_date").toLocalDate();
                        long days = ChronoUnit.DAYS.between(due, today);
                        out.println("<tr><td>" + HtmlUtil.escape(rs.getString("title")) + "</td><td>"
                                + rs.getDate("borrow_date") + "</td><td>" + rs.getDate("due_date") + "</td><td>"
                                + daysBadge(days) + "</td></tr>");
                    }
                }
            }
            if (!anyUnreturned) {
                out.println("<tr class='empty-row'><td colspan='4'>暂无</td></tr>");
            }
            out.println("</table></div>");

            // 已归还的超期记录（历史违规）
            out.println("<h3>已归还的超期记录（历史违规）</h3>");
            out.println("<div class='table-wrap'><table>");
            out.println("<tr><th>书名</th><th>借书日期</th><th>应还日期</th><th>还书日期</th><th>超期天数</th></tr>");
            String sql = "SELECT br.*, b.title FROM borrow_records br JOIN books b ON br.book_id=b.id "
                    + "WHERE br.user_id=? AND br.is_overdue=1";
            boolean anyHistory = false;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        anyHistory = true;
                        LocalDate due = rs.getDate("due_date").toLocalDate();
                        LocalDate ret = rs.getDate("return_date").toLocalDate();
                        long days = ChronoUnit.DAYS.between(due, ret);
                        out.println("<tr><td>" + HtmlUtil.escape(rs.getString("title")) + "</td><td>"
                                + rs.getDate("borrow_date") + "</td><td>" + rs.getDate("due_date") + "</td><td>"
                                + rs.getDate("return_date") + "</td><td>" + daysBadge(days) + "</td></tr>");
                    }
                }
            }
            if (!anyHistory) {
                out.println("<tr class='empty-row'><td colspan='5'>暂无违规记录，保持住！</td></tr>");
            }
            out.println("</table></div>");
        } catch (Exception e) {
            e.printStackTrace();
            out.println("<p>系统繁忙，请稍后重试。</p>");
        }
        out.println("</div>");
        PageUtil.foot(out);
    }

    /** 超期天数分级徽章：1-7 天橙色，超过 7 天红色 */
    private String daysBadge(long days) {
        String cls = days <= 7 ? "badge-orange" : "badge-red";
        return "<span class='badge " + cls + "'>" + days + " 天</span>";
    }

    private Integer parseInt(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
