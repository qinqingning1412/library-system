-- =============================================================
-- 给图书列表补充示例图书（可重复执行：已存在的书名不会重复插入）
-- 执行方式：mysql -uroot -p --default-character-set=utf8mb4 library_db < sql/more_books.sql
-- 库存设计：多数充足；《深入理解计算机系统》《编译原理》=1（演示“库存紧张”）；
--          《计算机组成原理》=0（演示“已借完”）
-- =============================================================
USE library_db;

INSERT INTO books (title, author, stock)
SELECT 'Java 核心技术', 'Cay S. Horstmann', 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = 'Java 核心技术');

INSERT INTO books (title, author, stock)
SELECT '算法导论', 'Thomas H. Cormen', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '算法导论');

INSERT INTO books (title, author, stock)
SELECT 'C 程序设计语言', 'Brian W. Kernighan', 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = 'C 程序设计语言');

INSERT INTO books (title, author, stock)
SELECT '数据结构', '严蔚敏', 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '数据结构');

INSERT INTO books (title, author, stock)
SELECT '计算机网络', '谢希仁', 4 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '计算机网络');

INSERT INTO books (title, author, stock)
SELECT '操作系统概念', 'Abraham Silberschatz', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '操作系统概念');

INSERT INTO books (title, author, stock)
SELECT '数据库系统概论', '王珊', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '数据库系统概论');

INSERT INTO books (title, author, stock)
SELECT '计算机组成原理', '唐朔飞', 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '计算机组成原理');

INSERT INTO books (title, author, stock)
SELECT '深入理解计算机系统', 'Randal E. Bryant', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '深入理解计算机系统');

INSERT INTO books (title, author, stock)
SELECT '编译原理', 'Alfred V. Aho', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '编译原理');

INSERT INTO books (title, author, stock)
SELECT 'Python 编程：从入门到实践', 'Eric Matthes', 4 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = 'Python 编程：从入门到实践');

INSERT INTO books (title, author, stock)
SELECT '人工智能：一种现代方法', 'Stuart Russell', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '人工智能：一种现代方法');

INSERT INTO books (title, author, stock)
SELECT '软件工程', '张海藩', 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '软件工程');

INSERT INTO books (title, author, stock)
SELECT '高等数学（同济第七版）', '同济大学数学系', 6 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '高等数学（同济第七版）');

INSERT INTO books (title, author, stock)
SELECT '三国演义', '罗贯中', 3 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '三国演义');

INSERT INTO books (title, author, stock)
SELECT '红楼梦', '曹雪芹', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '红楼梦');

INSERT INTO books (title, author, stock)
SELECT '活着', '余华', 5 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '活着');

INSERT INTO books (title, author, stock)
SELECT '平凡的世界', '路遥', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '平凡的世界');

INSERT INTO books (title, author, stock)
SELECT '时间简史', '史蒂芬·霍金', 2 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM books WHERE title = '时间简史');

SELECT COUNT(*) AS 总数 FROM books;
