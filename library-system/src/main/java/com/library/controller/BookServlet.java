package com.library.controller;

import com.library.dao.DBUtil;
import com.library.util.HtmlUtil;
import com.library.util.PageUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;
import java.time.LocalDate;

@WebServlet(urlPatterns = {"/books", "/borrow"})
public class BookServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        resp.setContentType("text/html;charset=UTF-8");

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            resp.sendRedirect(req.getContextPath() + "/login.html");
            return;
        }

        String path = req.getServletPath();
        if ("/borrow".equals(path)) {
            // 写操作不走 GET：旧链接/浏览器预取不允许直接借书，一律回列表用按钮借阅
            resp.sendRedirect(req.getContextPath() + "/books");
        } else {
            showBooks(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        resp.setContentType("text/html;charset=UTF-8");
        req.setCharacterEncoding("UTF-8");

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            resp.sendRedirect(req.getContextPath() + "/login.html");
            return;
        }
        int userId = (int) session.getAttribute("userId");

        if ("/borrow".equals(req.getServletPath())) {
            handleBorrow(req, resp, session, userId);
        } else {
            resp.sendRedirect(req.getContextPath() + "/books");
        }
    }

    // 显示图书列表
    private void showBooks(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession();

        PageUtil.head(out, req, session, "图书列表");
        PageUtil.flashBanner(out, session);   // 借阅成功/失败的反馈横幅

        out.println("<div class='card'><h2>图书列表</h2>");
        out.println("<div class='table-wrap'><table>");
        out.println("<tr><th>书名</th><th>作者</th><th>可借数量</th><th>状态</th><th>操作</th></tr>");

        int rows = 0;
        try (Connection conn = DBUtil.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, title, author, stock FROM books")) {
            while (rs.next()) {
                rows++;
                int id = rs.getInt("id");
                int stock = rs.getInt("stock");
                String title = rs.getString("title");
                out.println("<tr><td>" + HtmlUtil.escape(title) + "</td><td>"
                        + HtmlUtil.escape(rs.getString("author")) + "</td><td>" + stock + "</td><td>");
                // 库存状态徽章：绿=可借，橙=库存紧张，灰=已借完
                if (stock <= 0) {
                    out.println("<span class='badge badge-gray'>已借完</span>");
                } else if (stock <= 2) {
                    out.println("<span class='badge badge-orange'>库存紧张</span>");
                } else {
                    out.println("<span class='badge badge-green'>可借</span>");
                }
                out.println("</td><td>");
                if (stock > 0) {
                    // 写操作用 POST 表单：确认弹窗防误触，提交后按钮置灰防连点
                    PageUtil.postButton(out, "borrow", "bookId", String.valueOf(id),
                            "借阅", "确定借阅《" + title + "》吗？", "btn btn-sm");
                }
                out.println("</td></tr>");
            }
        } catch (Exception e) {
            e.printStackTrace();
            out.println("<tr class='empty-row'><td colspan='5'>加载失败，请稍后重试。</td></tr>");
        }
        if (rows == 0) {
            out.println("<tr class='empty-row'><td colspan='5'>暂无图书</td></tr>");
        }
        out.println("</table></div></div>");
        PageUtil.foot(out);
    }

    // 处理借书：事务 + 条件更新，杜绝并发超借和数据不一致；结果用 flash 反馈回列表
    private void handleBorrow(HttpServletRequest req, HttpServletResponse resp,
                              HttpSession session, int userId) throws IOException {
        Integer bookId = parseInt(req.getParameter("bookId"));
        if (bookId == null) {
            PageUtil.flashSet(session, "error", "参数错误。");
            resp.sendRedirect(req.getContextPath() + "/books");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 1. 账号状态检查
                try (PreparedStatement ps = conn.prepareStatement("SELECT is_disabled FROM users WHERE id=?")) {
                    ps.setInt(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt("is_disabled") == 1) {
                            conn.rollback();
                            PageUtil.flashSet(session, "error", "账号已停用，无法借阅。");
                            resp.sendRedirect(req.getContextPath() + "/books");
                            return;
                        }
                    }
                }

                // 2. 同一本未归还时不允许重复借（同时挡住双击重复提交）
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(*) FROM borrow_records WHERE user_id=? AND book_id=? AND return_date IS NULL")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            conn.rollback();
                            PageUtil.flashSet(session, "error", "您已借阅该书且尚未归还。");
                            resp.sendRedirect(req.getContextPath() + "/books");
                            return;
                        }
                    }
                }

                // 3. 原子扣库存：条件更新代替“先查后改”，并发下也不会把库存扣成负数
                int updated;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE books SET stock = stock - 1 WHERE id=? AND stock > 0")) {
                    ps.setInt(1, bookId);
                    updated = ps.executeUpdate();
                }
                if (updated == 0) {
                    conn.rollback();
                    PageUtil.flashSet(session, "error", "图书已借完。");
                    resp.sendRedirect(req.getContextPath() + "/books");
                    return;
                }

                // 4. 写借阅记录（借期 7 天）
                LocalDate today = LocalDate.now();
                LocalDate due = today.plusDays(7);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO borrow_records (user_id, book_id, borrow_date, due_date) VALUES (?,?,?,?)")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, bookId);
                    ps.setDate(3, Date.valueOf(today));
                    ps.setDate(4, Date.valueOf(due));
                    ps.executeUpdate();
                }

                conn.commit();
                PageUtil.flashSet(session, "success",
                        "借阅成功，应还日期：" + due + "（借期 7 天）。");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        } catch (Exception e) {
            e.printStackTrace();
            PageUtil.flashSet(session, "error", "借书失败，请稍后重试。");
        }
        resp.sendRedirect(req.getContextPath() + "/books");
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
