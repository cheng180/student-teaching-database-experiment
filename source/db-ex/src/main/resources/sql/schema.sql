-- ============================================================================
--  学生教务管理系统 —— 数据库建表脚本
--  目标库：ex-2（MySQL 8.0.46）
--  说明：本脚本包含完整的实体完整性、参照完整性、用户定义完整性约束，
--        以及针对实际查询模式设计的索引。
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 0. 建库
-- ---------------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `ex-2`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `ex-2`;

-- 按外键依赖倒序删除，便于重复执行
DROP TABLE IF EXISTS SC;
DROP TABLE IF EXISTS Course;
DROP TABLE IF EXISTS Student;

-- ---------------------------------------------------------------------------
-- 1. 学生表 Student
-- ---------------------------------------------------------------------------
CREATE TABLE Student (
    Sno    varchar(8)  NOT NULL COMMENT '学号',
    Sname  varchar(20) NOT NULL COMMENT '姓名',
    Ssex   char(2)              COMMENT '性别',
    Sage   smallint             COMMENT '年龄',
    Sdept  varchar(20)          COMMENT '所在院系',

    -- 实体完整性：学号为主键
    CONSTRAINT pk_student PRIMARY KEY (Sno),

    -- 用户定义完整性：姓名唯一、性别与年龄取值受限
    CONSTRAINT uk_student_sname UNIQUE (Sname),
    CONSTRAINT ck_student_sex   CHECK (Ssex IN ('男', '女')),
    CONSTRAINT ck_student_age   CHECK (Sage BETWEEN 15 AND 60)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '学生表';

-- ---------------------------------------------------------------------------
-- 2. 课程表 Course
-- ---------------------------------------------------------------------------
CREATE TABLE Course (
    Cno     char(5)     NOT NULL COMMENT '课程号',
    Cname   varchar(40) NOT NULL COMMENT '课程名',
    Ccredit smallint             COMMENT '学分',
    Cpno    char(5)              COMMENT '先修课程号',

    -- 实体完整性
    CONSTRAINT pk_course PRIMARY KEY (Cno),

    -- 参照完整性：先修课必须是本表中已存在的课程（自引用外键）
    CONSTRAINT fk_course_cpno FOREIGN KEY (Cpno) REFERENCES Course (Cno)
        ON DELETE SET NULL ON UPDATE CASCADE,

    -- 用户定义完整性：学分范围
    CONSTRAINT ck_course_credit CHECK (Ccredit BETWEEN 1 AND 10)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '课程表';

-- ---------------------------------------------------------------------------
-- 3. 选课表 SC（多对多联系）
-- ---------------------------------------------------------------------------
CREATE TABLE SC (
    Sno   varchar(8) NOT NULL COMMENT '学号',
    Cno   char(5)    NOT NULL COMMENT '课程号',
    Grade smallint            COMMENT '成绩',

    -- 实体完整性：复合主键，保证同一学生同一课程只选一次
    CONSTRAINT pk_sc PRIMARY KEY (Sno, Cno),

    -- 参照完整性：级联删除/更新
    CONSTRAINT fk_sc_student FOREIGN KEY (Sno) REFERENCES Student (Sno)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_sc_course  FOREIGN KEY (Cno) REFERENCES Course (Cno)
        ON DELETE CASCADE ON UPDATE CASCADE,

    -- 用户定义完整性：成绩范围（允许 NULL 表示未录入）
    CONSTRAINT ck_sc_grade CHECK (Grade IS NULL OR Grade BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '选课成绩表';

-- ---------------------------------------------------------------------------
-- 4. 索引设计
--    原则：只为「真实存在的查询模式」建索引，避免过度索引拖慢写入。
--    InnoDB 中主键已自动建立聚簇索引，复合主键 (Sno, Cno) 的最左前缀
--    可覆盖「按学号查」，因此这两者不再重复建索引。
-- ---------------------------------------------------------------------------

-- 场景：学生列表按院系筛选、按院系分组统计（GROUP BY Sdept）
CREATE INDEX idx_student_dept ON Student (Sdept);

-- 场景：课程列表自连接取先修课名称（LEFT JOIN Course p ON c.Cpno = p.Cno）
--      MySQL 不会自动为外键列建索引之外再用，这里显式声明便于观察执行计划
CREATE INDEX idx_course_cpno ON Course (Cpno);

-- 场景：按课程查选课记录（SC 复合主键最左前缀是 Sno，按 Cno 查无法命中，
--      必须单独建索引，否则「某课程的选课名单」「每门课平均分」会全表扫描）
CREATE INDEX idx_sc_cno ON SC (Cno);

-- 场景：成绩区间查询与分档统计（WHERE Grade >= 60、CASE WHEN Grade >= 90）
CREATE INDEX idx_sc_grade ON SC (Grade);

-- ---------------------------------------------------------------------------
-- 5. 视图：学生选课明细视图（简化多表连接，同时起到列级访问控制作用）
-- ---------------------------------------------------------------------------
CREATE OR REPLACE VIEW v_student_course AS
SELECT s.Sno             AS 学号,
       s.Sname           AS 姓名,
       s.Sdept           AS 院系,
       c.Cno             AS 课程号,
       c.Cname           AS 课程名,
       c.Ccredit         AS 学分,
       sc.Grade          AS 成绩
FROM Student s
         JOIN SC sc ON s.Sno = sc.Sno
         JOIN Course c ON sc.Cno = c.Cno;

-- ---------------------------------------------------------------------------
-- 6. 示例数据（如需重建数据时使用；现有 ex-2 库已有数据，可跳过本节）
-- ---------------------------------------------------------------------------
INSERT INTO Student (Sno, Sname, Ssex, Sage, Sdept) VALUES
    ('20260001', '李勇',   '男', 20, '计算机学院'),
    ('20260002', '刘晨',   '女', 19, '计算机学院'),
    ('20260003', '王敏',   '女', 21, '软件学院'),
    ('20260004', '张立',   '男', 22, '软件学院'),
    ('20260005', '陈华',   '男', 20, '电子信息学院');

INSERT INTO Course (Cno, Cname, Ccredit, Cpno) VALUES
    ('C01', '高等数学',     4, NULL),
    ('C02', '线性代数',     3, 'C01'),
    ('C03', '大学英语',     2, NULL),
    ('C04', '程序设计基础', 3, NULL),
    ('C05', '数据结构',     4, 'C04');

INSERT INTO SC (Sno, Cno, Grade) VALUES
    ('20260001', 'C01', 92),
    ('20260001', 'C02', 85),
    ('20260002', 'C01', 78),
    ('20260003', 'C03', 88),
    ('20260004', 'C04', 95);
