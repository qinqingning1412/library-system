package com.library.controller;

import com.library.dao.DBUtil;
import com.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        // 设置编码，防止中文乱码
        req.setCharacterEncoding("UTF-8");

        String username = req.getParameter("username");
        String password = req.getParameter("password");

        // 参数校验：错误提示统一重定向回登录页就地显示（?error=xxx），不再输出裸文字页
        if (isBlank(username) || isBlank(password)) {
            resp.sendRedirect(req.getContextPath() + "/login.html?error=empty");
            return;
        }

        try (Connection conn = DBUtil.getConnection()) {
            String stored;
            int userId;
            String role;
            int disabled;
            String sql = "SELECT id, username, password, role, is_disabled FROM users WHERE username = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        resp.sendRedirect(req.getContextPath() + "/login.html?error=1");
                        return;
                    }
                    stored = rs.getString("password");
                    userId = rs.getInt("id");
                    role = rs.getString("role");
                    disabled = rs.getInt("is_disabled");
                }
            }

            // 密码在 Java 侧比对（存储为 sha256$盐$哈希，兼容历史明文）
            if (!PasswordUtil.matches(password, stored)) {
                resp.sendRedirect(req.getContextPath() + "/login.html?error=1");
                return;
            }

            // 历史明文密码：登录成功后就地升级为哈希，无需重置密码。
            // 升级失败不能阻断登录（例如旧表字段太短），只记录日志
            if (PasswordUtil.needsRehash(stored)) {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET password=? WHERE id=?")) {
                    ps.setString(1, PasswordUtil.hash(password));
                    ps.setInt(2, userId);
                    ps.executeUpdate();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            // 先检查账号是否被停用
            if (disabled == 1) {
                resp.sendRedirect(req.getContextPath() + "/login.html?error=disabled");
                return;
            }

            // 防会话固定：登录成功后废弃旧会话、创建新会话再写入身份信息
            HttpSession old = req.getSession(false);
            if (old != null) {
                old.invalidate();
            }
            HttpSession session = req.getSession(true);
            session.setAttribute("userId", userId);
            session.setAttribute("username", username);
            session.setAttribute("role", role);

            // 跳转到图书列表
            resp.sendRedirect(req.getContextPath() + "/books");
        } catch (Exception e) {
            e.printStackTrace();
            // 不把异常细节（SQL、表结构等）回显给用户
            resp.sendRedirect(req.getContextPath() + "/login.html?error=sys");
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
