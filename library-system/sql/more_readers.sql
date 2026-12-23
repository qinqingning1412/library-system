-- =============================================================
-- 给系统补充读者账号（可重复执行：已存在的用户名不会重复插入）
-- 执行方式：mysql -uroot -p --default-character-set=utf8mb4 library_db < sql/more_readers.sql
-- 密码统一为 123456（明文入库，首次登录自动升级为 SHA-256 哈希存储）
-- 违规梯度设计：正常 / 违规1次 / 违规2次(临界) / 违规3次(已停用)
-- =============================================================
USE library_db;

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'zhangsan', '123456', 'user', 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'zhangsan');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'lisi', '123456', 'user', 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'lisi');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'wangwu', '123456', 'user', 1, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'wangwu');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'zhaoliu', '123456', 'user', 2, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'zhaoliu');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'sunqi', '123456', 'user', 3, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'sunqi');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'reader01', '123456', 'user', 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'reader01');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'reader02', '123456', 'user', 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'reader02');

INSERT INTO users (username, password, role, violation_count, is_disabled)
SELECT 'reader03', '123456', 'user', 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'reader03');

SELECT id, username, role, violation_count, is_disabled FROM users ORDER BY id;
