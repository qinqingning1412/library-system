-- =============================================================
-- 图书借阅系统 建库脚本
-- 执行方式：mysql -u root -p < sql/init.sql
-- 说明：本脚本按代码实际用到的表结构整理，可重复执行（先删后建）。
-- =============================================================

CREATE DATABASE IF NOT EXISTS library_db DEFAULT CHARACTER SET utf8mb4;
USE library_db;

DROP TABLE IF EXISTS borrow_records;
DROP TABLE IF EXISTS books;
DROP TABLE IF EXISTS users;

-- 用户表：role 取值 user/admin；violation_count 累计违规，>=3 自动停用
CREATE TABLE users (
    id              INT PRIMARY KEY AUTO_INCREMENT,
    username        VARCHAR(50)  NOT NULL UNIQUE,
    password        VARCHAR(255) NOT NULL COMMENT 'sha256$salt$hash；历史明文登录后自动升级',
    role            VARCHAR(10)  NOT NULL DEFAULT 'user',
    violation_count INT          NOT NULL DEFAULT 0,
    is_disabled     TINYINT(1)   NOT NULL DEFAULT 0
) COMMENT '用户表';

-- 图书表：stock 为当前可借数量
CREATE TABLE books (
    id     INT PRIMARY KEY AUTO_INCREMENT,
    title  VARCHAR(100) NOT NULL,
    author VARCHAR(50)  NOT NULL,
    stock  INT          NOT NULL DEFAULT 1 COMMENT '当前可借数量'
) COMMENT '图书表';

-- 借阅记录表：return_date 为空表示未归还；is_overdue 1=超期归还
CREATE TABLE borrow_records (
    id          INT PRIMARY KEY AUTO_INCREMENT,
    user_id     INT  NOT NULL,
    book_id     INT  NOT NULL,
    borrow_date DATE NOT NULL,
    due_date    DATE NOT NULL COMMENT '应还日期，借书日 + 7 天',
    return_date DATE NULL COMMENT '归还日期，NULL 表示未归还',
    is_overdue  TINYINT(1) NOT NULL DEFAULT 0,
    CONSTRAINT fk_br_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_br_book FOREIGN KEY (book_id) REFERENCES books(id)
) COMMENT '借阅记录表';

-- 初始账号（密码均为 123456 的明文，首次登录成功后自动升级为哈希存储）
-- 读者带违规梯度：正常 / 违规1次 / 违规2次(临界) / 违规3次(已停用)，便于演示业务规则
INSERT INTO users (username, password, role, violation_count, is_disabled) VALUES
    ('admin',    '123456', 'admin', 0, 0),
    ('student',  '123456', 'user',  0, 0),
    ('zhangsan', '123456', 'user',  0, 0),
    ('lisi',     '123456', 'user',  0, 0),
    ('wangwu',   '123456', 'user',  1, 0),
    ('zhaoliu',  '123456', 'user',  2, 0),
    ('sunqi',    '123456', 'user',  3, 1),
    ('reader01', '123456', 'user',  0, 0),
    ('reader02', '123456', 'user',  0, 0),
    ('reader03', '123456', 'user',  0, 0);

INSERT INTO books (title, author, stock) VALUES
    ('Java Web开发',                '张三',                 2),
    ('HTML基础',                    '李四',                 1),
    ('Java 核心技术',               'Cay S. Horstmann',     3),
    ('算法导论',                    'Thomas H. Cormen',     2),
    ('C 程序设计语言',              'Brian W. Kernighan',   3),
    ('数据结构',                    '严蔚敏',               3),
    ('计算机网络',                  '谢希仁',               4),
    ('操作系统概念',                'Abraham Silberschatz', 2),
    ('数据库系统概论',              '王珊',                 2),
    ('计算机组成原理',              '唐朔飞',               0),  -- 演示“已借完”
    ('深入理解计算机系统',          'Randal E. Bryant',     1),  -- 演示“库存紧张”
    ('编译原理',                    'Alfred V. Aho',        1),  -- 演示“库存紧张”
    ('Python 编程：从入门到实践',   'Eric Matthes',         4),
    ('人工智能：一种现代方法',      'Stuart Russell',       2),
    ('软件工程',                    '张海藩',               3),
    ('高等数学（同济第七版）',      '同济大学数学系',       6),
    ('三国演义',                    '罗贯中',               3),
    ('红楼梦',                      '曹雪芹',               2),
    ('活着',                        '余华',                 5),
    ('平凡的世界',                  '路遥',                 2),
    ('时间简史',                    '史蒂芬·霍金',          2);
