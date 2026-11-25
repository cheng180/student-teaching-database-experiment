-- ============================================================================
--  在已有的 ex-2 库上补充「索引」与「用户定义完整性约束」
--  适用前提：表中已有数据，且数据已满足约束条件（否则 ALTER 会失败）
--  执行方式：先设置 DB_PASSWORD，再通过 docker exec 连接 mysql-test 的 ex-2 数据库
-- ============================================================================

USE `ex-2`;

-- ---------------------------------------------------------------------------
-- 一、检查现有数据是否满足约束（全部应为 0 才能继续）
-- ---------------------------------------------------------------------------
SELECT 'Ssex 越界数'  AS 检查项, COUNT(*) AS 数量 FROM Student WHERE Ssex IS NOT NULL AND Ssex NOT IN ('男','女')
UNION ALL SELECT 'Sage 越界数',    COUNT(*) FROM Student WHERE Sage IS NOT NULL AND (Sage < 15 OR Sage > 60)
UNION ALL SELECT 'Ccredit 越界数', COUNT(*) FROM Course  WHERE Ccredit IS NOT NULL AND (Ccredit < 1 OR Ccredit > 10)
UNION ALL SELECT 'Grade 越界数',   COUNT(*) FROM SC      WHERE Grade IS NOT NULL AND (Grade < 0 OR Grade > 100)
UNION ALL SELECT 'Sname 重复数',   COUNT(*) FROM (SELECT Sname FROM Student WHERE Sname IS NOT NULL GROUP BY Sname HAVING COUNT(*) > 1) t;

-- ---------------------------------------------------------------------------
-- 二、补充索引（每条都对应真实查询场景）
-- ---------------------------------------------------------------------------

-- 场景：学生列表按院系筛选 / 按院系分组统计
CREATE INDEX idx_student_dept ON Student (Sdept);

-- 场景：成绩区间查询（WHERE Grade >= 60）与分档统计（CASE WHEN Grade >= 90）
CREATE INDEX idx_sc_grade ON SC (Grade);

-- 说明：以下索引 ex-2 库中已由主键/外键自动创建，无需重复建立
--   Student.Sname  → 唯一索引（原始表已定义 UNIQUE）
--   SC.Cno         → 外键索引（fk_sc_course）
--   Course.Cpno    → 外键索引（fk_course_cpno）

-- ---------------------------------------------------------------------------
-- 三、用户定义完整性约束（CHECK）
--     MySQL 8.0.16 起真正生效（此前版本只解析不执行）
-- ---------------------------------------------------------------------------
ALTER TABLE Student
    ADD CONSTRAINT ck_student_sex CHECK (Ssex IN ('男', '女')),
    ADD CONSTRAINT ck_student_age CHECK (Sage IS NULL OR Sage BETWEEN 15 AND 60);

ALTER TABLE Course
    ADD CONSTRAINT ck_course_credit CHECK (Ccredit IS NULL OR Ccredit BETWEEN 1 AND 10);

ALTER TABLE SC
    ADD CONSTRAINT ck_sc_grade CHECK (Grade IS NULL OR Grade BETWEEN 0 AND 100);

-- ---------------------------------------------------------------------------
-- 四、验证结果
-- ---------------------------------------------------------------------------
SELECT TABLE_NAME AS 表名, CONSTRAINT_NAME AS 约束名, CONSTRAINT_TYPE AS 约束类型
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = 'ex-2'
ORDER BY TABLE_NAME, CONSTRAINT_TYPE;

SELECT TABLE_NAME AS 表名, INDEX_NAME AS 索引名,
       GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS 列,
       IF(NON_UNIQUE = 0, '唯一', '普通') AS 类型
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = 'ex-2'
GROUP BY TABLE_NAME, INDEX_NAME, NON_UNIQUE
ORDER BY TABLE_NAME, INDEX_NAME;
