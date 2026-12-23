package com.library.dao;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 数据库连接工具。
 * 连接参数从 classpath 下的 db.properties 读取，不再硬编码在源码里。
 */
public class DBUtil {

    private static final String URL;
    private static final String USER;
    private static final String PASSWORD;

    static {
        Properties props = new Properties();
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError("读取 db.properties 失败：" + e.getMessage());
        }
        URL = props.getProperty("jdbc.url",
                "jdbc:mysql://localhost:3306/library_db?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8");
        USER = props.getProperty("jdbc.user", "root");
        PASSWORD = props.getProperty("jdbc.password", "123456");
    }

    private DBUtil() {
    }

    /**
     * 获取一个新连接（JDBC 4.0 起驱动自动注册，无需 Class.forName）。
     * 调用方必须用 try-with-resources 关闭连接。
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
