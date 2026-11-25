-- 这些语句在 mysql 命令中通过 --database=ex-2 执行。

-- 第28题：按当前数据库实际学号，将 2026001 的 C01 成绩修改为 95
UPDATE SC
SET Grade = 95
WHERE Sno = '2026001' AND Cno = 'C01';

-- 第29题：将所有低于 60 分且已录入的成绩加 5 分
UPDATE SC
SET Grade = Grade + 5
WHERE Grade < 60 AND Grade IS NOT NULL;

-- 第30题：删除指定学生的一条选课记录
DELETE FROM SC
WHERE Sno = '2026001' AND Cno = 'C05';
