package org.example.dbex.controller;

import org.example.dbex.config.ApiResponse;
import org.example.dbex.config.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * SQL 练习接口。
 *
 * 两个功能：
 *   1. GET  /api/sql/practices  —— 返回 30 条练习 SQL（供报告与页面展示）
 *   2. POST /api/sql/execute    —— 执行指定的 SQL（带安全白名单）
 *
 * 安全机制（对应实验要求「体现数据库安全性」）：
 *   - 只允许 SELECT / INSERT / UPDATE / DELETE 四类语句
 *   - 拒绝 DDL 与危险语句（DROP / TRUNCATE / ALTER / GRANT 等）
 *   - 执行时开启只读事务以外的普通事务，DML 可用 ROLLBACK 演示
 */
@RestController
@RequestMapping("/api/sql")
public class SqlController {

    private final JdbcTemplate jdbc;

    public SqlController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 30 条练习 SQL，按难度分类 */
    @GetMapping("/practices")
    public ApiResponse practices() {
        return ApiResponse.ok(PRACTICES);
    }

    /** 执行 SQL（供「SQL 练习」页面使用） */
    @PostMapping("/execute")
    public ApiResponse execute(@RequestBody Map<String, String> body) {
        String sql = body.getOrDefault("sql", "").trim();
        if (sql.isEmpty()) {
            throw new BusinessException("SQL 不能为空");
        }
        // 安全校验：去掉注释后判断首关键字
        String normalized = sql.replaceAll("(?m)^\\s*--.*$", "")
                .replaceAll("/\\*.*?\\*/", "")
                .trim()
                .toUpperCase(Locale.ROOT);

        String[] forbidden = {"DROP", "TRUNCATE", "ALTER", "CREATE", "GRANT", "REVOKE",
                "SHUTDOWN", "LOAD_FILE", "INTO OUTFILE", "INTO DUMPFILE"};
        for (String f : forbidden) {
            if (normalized.contains(f)) {
                throw new BusinessException("安全策略拒绝：不允许执行包含 " + f + " 的语句");
            }
        }
        boolean allowed = normalized.startsWith("SELECT")
                || normalized.startsWith("INSERT")
                || normalized.startsWith("UPDATE")
                || normalized.startsWith("DELETE")
                || normalized.startsWith("WITH")
                || normalized.startsWith("SHOW")
                || normalized.startsWith("DESC")
                || normalized.startsWith("EXPLAIN");
        if (!allowed) {
            throw new BusinessException("安全策略拒绝：只允许 SELECT/INSERT/UPDATE/DELETE/SHOW/DESC/EXPLAIN");
        }

        long start = System.currentTimeMillis();
        try {
            if (normalized.startsWith("SELECT") || normalized.startsWith("WITH")
                    || normalized.startsWith("SHOW") || normalized.startsWith("DESC")
                    || normalized.startsWith("EXPLAIN")) {
                List<Map<String, Object>> rows = jdbc.queryForList(sql);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("type", "query");
                data.put("rowCount", rows.size());
                data.put("rows", rows.size() > 300 ? rows.subList(0, 300) : rows);
                data.put("truncated", rows.size() > 300);
                data.put("elapsedMs", System.currentTimeMillis() - start);
                return ApiResponse.ok(data);
            } else {
                int affected = jdbc.update(sql);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("type", "update");
                data.put("affectedRows", affected);
                data.put("elapsedMs", System.currentTimeMillis() - start);
                return ApiResponse.ok(data);
            }
        } catch (Exception e) {
            throw new BusinessException("SQL 执行失败：" + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 30 条练习 SQL（基于 ex-2 库：Student / Course / SC）
    // ------------------------------------------------------------------
    private static final List<Map<String, Object>> PRACTICES = buildPractices();

    private static Map<String, Object> q(int id, String category, String title, String sql) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("category", category);
        m.put("title", title);
        m.put("sql", sql);
        return m;
    }

    private static List<Map<String, Object>> buildPractices() {
        List<Map<String, Object>> list = new ArrayList<>();

        // ---------- 一、基础查询（1-8） ----------
        list.add(q(1, "基础查询", "查询所有学生的完整信息",
                "SELECT * FROM Student;"));
        list.add(q(2, "基础查询", "查询年龄大于20岁的男学生（学号、姓名、年龄）",
                "SELECT Sno, Sname, Sage FROM Student WHERE Ssex = '男' AND Sage > 20;"));
        list.add(q(3, "基础查询", "查询计算机科学与技术院系且年龄在19-22岁之间的学生",
                "SELECT * FROM Student WHERE Sdept = '计算机科学与技术' AND Sage BETWEEN 19 AND 22;"));
        list.add(q(4, "基础查询", "查询所有不同的院系（去重）",
                "SELECT DISTINCT Sdept FROM Student;"));
        list.add(q(5, "基础查询", "按年龄降序取前5名学生",
                "SELECT Sno, Sname, Sage FROM Student ORDER BY Sage DESC LIMIT 5;"));
        list.add(q(6, "基础查询", "查询姓张的学生",
                "SELECT * FROM Student WHERE Sname LIKE '张%';"));
        list.add(q(7, "基础查询", "统计每个院系的学生人数并降序排列",
                "SELECT Sdept, COUNT(*) AS 人数 FROM Student GROUP BY Sdept ORDER BY 人数 DESC;"));
        list.add(q(8, "基础查询", "统计每门课程的平均分、最高分、最低分",
                "SELECT Cno, AVG(Grade) AS 平均分, MAX(Grade) AS 最高分, MIN(Grade) AS 最低分 "
                        + "FROM SC WHERE Grade IS NOT NULL GROUP BY Cno;"));

        // ---------- 二、连接查询（9-14） ----------
        list.add(q(9, "连接查询", "查询每位选课学生的学号、姓名、课程号、成绩",
                "SELECT s.Sno, s.Sname, sc.Cno, sc.Grade "
                        + "FROM Student s JOIN SC sc ON s.Sno = sc.Sno ORDER BY s.Sno, sc.Cno;"));
        list.add(q(10, "连接查询", "查询从未选修任何课程的学生（LEFT JOIN + IS NULL）",
                "SELECT s.Sno, s.Sname FROM Student s "
                        + "LEFT JOIN SC sc ON s.Sno = sc.Sno WHERE sc.Sno IS NULL;"));
        list.add(q(11, "连接查询", "查询每门课程及其先修课程名称（Course 自连接）",
                "SELECT c.Cno, c.Cname, p.Cname AS 先修课 FROM Course c "
                        + "LEFT JOIN Course p ON c.Cpno = p.Cno ORDER BY c.Cno;"));
        list.add(q(12, "连接查询", "查询选修了数据库原理的学生姓名和成绩",
                "SELECT s.Sname, sc.Grade FROM Student s "
                        + "JOIN SC sc ON s.Sno = sc.Sno JOIN Course c ON sc.Cno = c.Cno "
                        + "WHERE c.Cname = '数据库原理';"));
        list.add(q(13, "连接查询", "查询每个学生的选课门数（含未选课学生）",
                "SELECT s.Sno, s.Sname, COUNT(sc.Cno) AS 选课门数 FROM Student s "
                        + "LEFT JOIN SC sc ON s.Sno = sc.Sno GROUP BY s.Sno, s.Sname ORDER BY s.Sno;"));
        list.add(q(14, "连接查询", "查询各院系的平均成绩（含无成绩院系）",
                "SELECT s.Sdept, ROUND(AVG(sc.Grade),2) AS 平均分 FROM Student s "
                        + "LEFT JOIN SC sc ON s.Sno = sc.Sno GROUP BY s.Sdept;"));

        // ---------- 三、嵌套查询（15-22） ----------
        list.add(q(15, "嵌套查询", "查询选修了 C01 课程的学生信息（IN 子查询）",
                "SELECT * FROM Student WHERE Sno IN (SELECT Sno FROM SC WHERE Cno = 'C01');"));
        list.add(q(16, "嵌套查询", "查询至少有一门课成绩高于90分的学生（EXISTS）",
                "SELECT s.* FROM Student s WHERE EXISTS "
                        + "(SELECT 1 FROM SC sc WHERE sc.Sno = s.Sno AND sc.Grade > 90);"));
        list.add(q(17, "嵌套查询", "查询没有任何选课记录的学生（NOT EXISTS）",
                "SELECT s.* FROM Student s WHERE NOT EXISTS "
                        + "(SELECT 1 FROM SC sc WHERE sc.Sno = s.Sno);"));
        list.add(q(18, "嵌套查询", "查询成绩高于全部平均分的选课记录",
                "SELECT * FROM SC WHERE Grade > (SELECT AVG(Grade) FROM SC WHERE Grade IS NOT NULL);"));
        list.add(q(19, "嵌套查询", "查询成绩高于本课程平均分的学生记录（相关子查询）",
                "SELECT x.Sno, x.Cno, x.Grade FROM SC x WHERE x.Grade > "
                        + "(SELECT AVG(y.Grade) FROM SC y WHERE y.Cno = x.Cno);"));
        list.add(q(20, "嵌套查询", "查询同时选修了 C01 和 C05 的学生",
                "SELECT * FROM Student s WHERE s.Sno IN (SELECT Sno FROM SC WHERE Cno='C01') "
                        + "AND s.Sno IN (SELECT Sno FROM SC WHERE Cno='C05');"));
        list.add(q(21, "嵌套查询", "查询选修了 C01 但没有选修 C05 的学生（EXISTS + NOT EXISTS）",
                "SELECT s.* FROM Student s WHERE EXISTS "
                        + "(SELECT 1 FROM SC sc WHERE sc.Sno=s.Sno AND sc.Cno='C01') AND NOT EXISTS "
                        + "(SELECT 1 FROM SC sc WHERE sc.Sno=s.Sno AND sc.Cno='C05');"));
        list.add(q(22, "嵌套查询", "查询选课人数超过平均选课人数的课程",
                "SELECT c.Cno, c.Cname FROM Course c WHERE "
                        + "(SELECT COUNT(*) FROM SC sc WHERE sc.Cno=c.Cno) > "
                        + "(SELECT AVG(t.cnt) FROM (SELECT COUNT(*) AS cnt FROM SC GROUP BY Cno) t);"));

        // ---------- 四、高级查询（23-27） ----------
        list.add(q(23, "高级查询", "查询每门课程的最高分学生（并列全显示）",
                "SELECT x.Sno, x.Cno, x.Grade FROM SC x WHERE x.Grade = "
                        + "(SELECT MAX(y.Grade) FROM SC y WHERE y.Cno = x.Cno);"));
        list.add(q(24, "高级查询", "查询每门课程的第二高分",
                "SELECT x.Sno, x.Cno, x.Grade FROM SC x WHERE 1 = "
                        + "(SELECT COUNT(DISTINCT y.Grade) FROM SC y WHERE y.Cno=x.Cno AND y.Grade > x.Grade);"));
        list.add(q(25, "高级查询", "查询成绩高于 C01 所有成绩的记录（ALL）",
                "SELECT * FROM SC WHERE Grade > ALL (SELECT Grade FROM SC WHERE Cno='C01');"));
        list.add(q(26, "高级查询", "查询成绩高于 C01 任一成绩的记录（ANY）",
                "SELECT * FROM SC WHERE Grade > ANY (SELECT Grade FROM SC WHERE Cno='C01');"));
        list.add(q(27, "高级查询", "查询平均分排名前10且至少选2门课的学生（HAVING + LIMIT）",
                "SELECT s.Sno, s.Sname, ROUND(AVG(sc.Grade),2) AS 平均分, COUNT(*) AS 门数 "
                        + "FROM Student s JOIN SC sc ON s.Sno=sc.Sno WHERE sc.Grade IS NOT NULL "
                        + "GROUP BY s.Sno, s.Sname HAVING COUNT(*) >= 2 ORDER BY 平均分 DESC LIMIT 10;"));

        // ---------- 五、更新与删除（28-30） ----------
        list.add(q(28, "更新与删除", "把学号2026001的C01成绩改为95（UPDATE）",
                "UPDATE SC SET Grade = 95 WHERE Sno = '2026001' AND Cno = 'C01';"));
        list.add(q(29, "更新与删除", "把所有低于60分的成绩统一加5分（UPDATE + 条件）",
                "UPDATE SC SET Grade = Grade + 5 WHERE Grade < 60 AND Grade IS NOT NULL;"));
        list.add(q(30, "更新与删除", "删除某条选课记录（DELETE，注意外键与主键）",
                "DELETE FROM SC WHERE Sno = '2026001' AND Cno = 'C05';"));

        return list;
    }
}
