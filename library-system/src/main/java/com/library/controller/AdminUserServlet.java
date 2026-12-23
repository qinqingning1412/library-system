package com.library.controller;

import com.library.dao.DBUtil;
import com.library.util.HtmlUtil;
import com.library.util.PageUtil;
import com.library.util.PasswordUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;

@WebServlet("/users")
public class AdminUserServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/html;charset=UTF-8");

        HttpSession session = req.getSession(false);
        if (session == null || !"admin".equals(session.getAttribute("role"))) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "无权限访问，仅管理员可用。", "books", "返回图书列表");
            return;
        }

        String action = req.getParameter("action");
        if ("add".equals(action)) {
            showAddForm(resp, req, session);
        } else if ("edit".equals(action)) {
            showEditForm(req, resp, session);
        } else {
            // 删除用户是写操作，只在 POST 里执行；GET 的 delete 链接统一回列表
            showUsers(req, resp, session);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        resp.setContentType("text/html;charset=UTF-8");

        HttpSession session = req.getSession(false);
        if (session == null || !"admin".equals(session.getAttribute("role"))) {
            PageUtil.messagePage(resp.getWriter(), req, session, "无权限。", "books", "返回图书列表");
            return;
        }

        String action = req.getParameter("action");
        if ("add".equals(action)) {
            addUser(req, resp, session);
        } else if ("edit".equals(action)) {
            updateUser(req, resp, session);
        } else if ("delete".equals(action)) {
            deleteUser(req, resp, session);
        } else {
            resp.sendRedirect(req.getContextPath() + "/users");
        }
    }

    // 用户列表：统计小卡 + 角色/状态徽章 + 行内操作按钮
    private void showUsers(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws IOException {
        PrintWriter out = resp.getWriter();
        PageUtil.head(out, req, session, "用户管理");
        PageUtil.flashBanner(out, session);

        int currentUserId = (int) session.getAttribute("userId");
        out.println("<div class='card'><h2>用户管理</h2>");
        out.println("<p><a class='btn' href='users?action=add'>增加用户</a></p>");

        // 先统计总数/正常/停用
        int total = 0, normal = 0, off = 0;

        out.println("<div class='table-wrap'><table>");
        out.println("<tr><th>ID</th><th>用户名</th><th>角色</th><th>违规次数</th><th>状态</th><th>操作</th></tr>");

        int rows = 0;
        try (Connection conn = DBUtil.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id, username, role, violation_count, is_disabled FROM users")) {
            while (rs.next()) {
                rows++;
                int id = rs.getInt("id");
                boolean disabled = rs.getInt("is_disabled") == 1;
                String username = rs.getString("username");
                String role = rs.getString("role");
                if (disabled) {
                    off++;
                } else {
                    normal++;
                }

                out.println("<tr><td>" + id + "</td><td>" + HtmlUtil.escape(username)
                        + "</td><td>" + ("admin".equals(role)
                                ? "<span class='badge badge-blue'>管理员</span>"
                                : "<span class='badge badge-gray'>普通用户</span>")
                        + "</td><td>" + rs.getInt("violation_count")
                        + "</td><td>" + (disabled
                                ? "<span class='badge badge-red'>停用</span>"
                                : "<span class='badge badge-green'>正常</span>")
                        + "</td><td>");
                out.println("<a class='link-btn' href='users?action=edit&id=" + id + "'>修改</a>");
                // 自己的行不显示删除按钮（后端仍保留“不能删自己”兜底）；删除走 POST + 确认带用户名
                if (id != currentUserId) {
                    PageUtil.postButton(out, "users?action=delete", "id", String.valueOf(id),
                            "删除", "确定删除用户 " + username + " 吗？其借阅记录将一并清理。", "link-btn danger");
                }
                out.println("</td></tr>");
            }
        } catch (Exception e) {
            e.printStackTrace();
            out.println("<tr class='empty-row'><td colspan='6'>加载失败，请稍后重试。</td></tr>");
        }
        total = rows;
        if (rows == 0) {
            out.println("<tr class='empty-row'><td colspan='6'>暂无用户</td></tr>");
        }
        out.println("</table></div>");

        // 统计小卡（表格渲染后回填）
        out.println("<div class='stat-cards' style='margin-top:16px;'>");
        out.println("<div class='stat-card'>用户总数<b>" + total + "</b></div>");
        out.println("<div class='stat-card'>正常<b>" + normal + "</b></div>");
        out.println("<div class='stat-card'>停用<b>" + off + "</b></div>");
        out.println("</div>");

        out.println("</div>");
        PageUtil.foot(out);
    }

    // 增加用户表单
    private void showAddForm(HttpServletResponse resp, HttpServletRequest req, HttpSession session) throws IOException {
        PrintWriter out = resp.getWriter();
        PageUtil.head(out, req, session, "增加用户");

        out.println("<div class='card'><h2>增加用户</h2>");
        out.println("<form method='post' action='users?action=add'"
                + " onsubmit=\"var b=this.querySelector('button'); b.disabled=true; b.textContent='提交中…';\">");
        out.println("<div class='form-row'><label>用户名：</label><input name='username' required></div>");
        out.println("<div class='form-row'><label>密码：</label><input type='password' name='password' required></div>");
        out.println("<div class='form-row'><label>角色：</label><select name='role'>");
        out.println("<option value='user'>普通用户</option><option value='admin'>管理员</option>");
        out.println("</select></div>");
        out.println("<button type='submit'>提交</button> <a class='action' href='users'>返回</a>");
        out.println("</form><p class='tip'>密码以哈希方式存储，不会明文保存。</p></div>");
        PageUtil.foot(out);
    }

    // 处理增加用户
    private void addUser(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws IOException {
        String username = req.getParameter("username");
        String password = req.getParameter("password");
        String role = req.getParameter("role");
        if (isBlank(username) || isBlank(password)) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "用户名和密码不能为空。", "users?action=add", "返回重试");
            return;
        }
        if (!"user".equals(role) && !"admin".equals(role)) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "角色不合法。", "users", "返回用户列表");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO users (username, password, role) VALUES (?,?,?)")) {
                ps.setString(1, username.trim());
                ps.setString(2, PasswordUtil.hash(password)); // 密码哈希存储
                ps.setString(3, role);
                ps.executeUpdate();
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "用户名已存在，请换一个。", "users?action=add", "返回重试");
            return;
        } catch (Exception e) {
            e.printStackTrace();
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "增加失败，请稍后重试。", "users", "返回用户列表");
            return;
        }
        PageUtil.flashSet(session, "success", "用户 " + username.trim() + " 创建成功。");
        resp.sendRedirect(req.getContextPath() + "/users");
    }

    // 修改用户表单
    private void showEditForm(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws IOException {
        Integer id = parseId(req.getParameter("id"));
        if (id == null) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "缺少用户ID。", "users", "返回用户列表");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT username, role, is_disabled FROM users WHERE id=?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        PageUtil.messagePage(resp.getWriter(), req, session,
                                "用户不存在。", "users", "返回用户列表");
                        return;
                    }
                    PrintWriter out = resp.getWriter();
                    PageUtil.head(out, req, session, "修改用户");

                    out.println("<div class='card'><h2>修改用户</h2>");
                    out.println("<form method='post' action='users?action=edit&id=" + id + "'"
                            + " onsubmit=\"var b=this.querySelector('button'); b.disabled=true; b.textContent='提交中…';\">");
                    // 注意：绝不能把密码回显到页面上，密码留空表示不修改
                    out.println("<div class='form-row'><label>用户名：</label><input name='username' value='"
                            + HtmlUtil.escape(rs.getString("username")) + "' required></div>");
                    out.println("<div class='form-row'><label>密码：</label><input type='password' name='password'"
                            + " placeholder='留空则不修改'></div>");
                    out.println("<div class='form-row'><label>角色：</label><select name='role'>");
                    out.println("<option value='user' " + ("user".equals(rs.getString("role")) ? "selected" : "")
                            + ">普通用户</option>");
                    out.println("<option value='admin' " + ("admin".equals(rs.getString("role")) ? "selected" : "")
                            + ">管理员</option></select></div>");
                    out.println("<div class='form-row'><label>状态：</label><select name='is_disabled'>");
                    out.println("<option value='0' " + (rs.getInt("is_disabled") == 0 ? "selected" : "")
                            + ">正常</option>");
                    out.println("<option value='1' " + (rs.getInt("is_disabled") == 1 ? "selected" : "")
                            + ">停用</option></select></div>");
                    out.println("<button type='submit'>保存</button> <a class='action' href='users'>返回</a>");
                    out.println("</form><p class='tip'>密码留空表示不修改原密码；新密码将以哈希方式存储。</p></div>");
                    PageUtil.foot(out);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "系统繁忙，请稍后重试。", "users", "返回用户列表");
        }
    }

    // 处理修改用户
    private void updateUser(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws IOException {
        Integer id = parseId(req.getParameter("id"));
        if (id == null) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "缺少用户ID。", "users", "返回用户列表");
            return;
        }
        String username = req.getParameter("username");
        String password = req.getParameter("password"); // 空串/null = 不修改密码
        String role = req.getParameter("role");
        Integer disabled = parseId(req.getParameter("is_disabled"));

        if (isBlank(username) || disabled == null || (disabled != 0 && disabled != 1)) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "参数不完整。", "users", "返回用户列表");
            return;
        }
        if (!"user".equals(role) && !"admin".equals(role)) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "角色不合法。", "users", "返回用户列表");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            if (isBlank(password)) {
                // 密码留空：只更新其他字段，不动密码
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET username=?, role=?, is_disabled=? WHERE id=?")) {
                    ps.setString(1, username.trim());
                    ps.setString(2, role);
                    ps.setInt(3, disabled);
                    ps.setInt(4, id);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET username=?, password=?, role=?, is_disabled=? WHERE id=?")) {
                    ps.setString(1, username.trim());
                    ps.setString(2, PasswordUtil.hash(password)); // 新密码同样哈希存储
                    ps.setString(3, role);
                    ps.setInt(4, disabled);
                    ps.setInt(5, id);
                    ps.executeUpdate();
                }
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "用户名已存在，请换一个。", "users", "返回用户列表");
            return;
        } catch (Exception e) {
            e.printStackTrace();
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "修改失败，请稍后重试。", "users", "返回用户列表");
            return;
        }
        PageUtil.flashSet(session, "success", "用户 " + username.trim() + " 修改成功。");
        resp.sendRedirect(req.getContextPath() + "/users");
    }

    // 删除用户：有未归还图书不允许删除，历史借阅记录在同一事务里清理
    private void deleteUser(HttpServletRequest req, HttpServletResponse resp, HttpSession session) throws IOException {
        Integer id = parseId(req.getParameter("id"));
        if (id == null) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "缺少用户ID。", "users", "返回用户列表");
            return;
        }

        int currentUserId = (int) session.getAttribute("userId");
        if (id == currentUserId) {
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "不能删除自己。", "users", "返回用户列表");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 有未归还图书的用户不能删，否则留下永远还不掉的借阅记录
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(*) FROM borrow_records WHERE user_id=? AND return_date IS NULL")) {
                    ps.setInt(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            conn.rollback();
                            PageUtil.messagePage(resp.getWriter(), req, session,
                                    "该用户还有未归还的图书，不能删除。", "users", "返回用户列表");
                            return;
                        }
                    }
                }
                // 清理历史借阅记录，避免外键约束报错/孤儿数据
                try (PreparedStatement ps = conn.prepareStatement(
                        "DELETE FROM borrow_records WHERE user_id=?")) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id=?")) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        } catch (Exception e) {
            e.printStackTrace();
            PageUtil.messagePage(resp.getWriter(), req, session,
                    "删除失败，请稍后重试。", "users", "返回用户列表");
            return;
        }
        PageUtil.flashSet(session, "success", "用户已删除。");
        resp.sendRedirect(req.getContextPath() + "/users");
    }

    private Integer parseId(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
