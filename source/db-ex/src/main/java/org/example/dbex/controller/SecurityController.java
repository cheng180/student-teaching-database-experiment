package org.example.dbex.controller;

import org.example.dbex.config.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 数据库安全性演示接口。
 *
 * 用同一个输入分别走「字符串拼接」与「参数化查询」，直观对比 SQL 注入的危害，
 * 用于实验报告第（4）项「体现数据库安全性和完整性约束机制」。
 *
 * 注意：拼接分支仅用于教学演示，生产代码中绝不能这样写。
 */
@RestController
@RequestMapping("/api/security")
public class SecurityController {

    private final JdbcTemplate jdbc;

    public SecurityController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * SQL 注入对比演示。
     * 正常输入：20260003
     * 攻击输入：' OR '1'='1
     */
    @GetMapping("/injection-demo")
    public ApiResponse injectionDemo(@RequestParam(defaultValue = "20260003") String input) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("input", input);

        // ---------- 危险写法：字符串拼接 ----------
        Map<String, Object> unsafe = new LinkedHashMap<>();
        String unsafeSql = "SELECT Sno, Sname, Sdept FROM Student WHERE Sno = '" + input + "'";
        unsafe.put("sql", unsafeSql);
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(unsafeSql);
            unsafe.put("rowCount", rows.size());
            unsafe.put("rows", rows.size() > 5 ? rows.subList(0, 5) : rows);
            unsafe.put("vulnerable", rows.size() > 1);
            unsafe.put("note", rows.size() > 1
                    ? "警告：一次查询返回了 " + rows.size() + " 行，注入成功，条件被绕过"
                    : "未触发注入");
        } catch (Exception e) {
            unsafe.put("error", e.getMessage());
        }
        result.put("unsafeConcat", unsafe);

        // ---------- 安全写法：参数化 ----------
        Map<String, Object> safe = new LinkedHashMap<>();
        String safeSql = "SELECT Sno, Sname, Sdept FROM Student WHERE Sno = ?";
        safe.put("sql", safeSql);
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(safeSql, input);
            safe.put("rowCount", rows.size());
            safe.put("rows", rows);
            safe.put("note", "参数化查询把输入整体当作字符串值，注入字符不会被解析为 SQL 语法");
        } catch (Exception e) {
            safe.put("error", e.getMessage());
        }
        result.put("safePrepared", safe);

        return ApiResponse.ok(result);
    }

    /** 当前数据库的完整性约束清单（主键、外键、唯一、CHECK） */
    @GetMapping("/constraints")
    public ApiResponse constraints() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);

        List<Map<String, Object>> keys = jdbc.queryForList(
                "SELECT tc.TABLE_NAME AS tableName, tc.CONSTRAINT_NAME AS constraintName, "
                        + "       tc.CONSTRAINT_TYPE AS constraintType, "
                        + "       GROUP_CONCAT(kcu.COLUMN_NAME ORDER BY kcu.ORDINAL_POSITION) AS columns, "
                        + "       kcu.REFERENCED_TABLE_NAME AS refTable, "
                        + "       kcu.REFERENCED_COLUMN_NAME AS refColumn "
                        + "FROM information_schema.TABLE_CONSTRAINTS tc "
                        + "LEFT JOIN information_schema.KEY_COLUMN_USAGE kcu "
                        + "  ON tc.CONSTRAINT_NAME = kcu.CONSTRAINT_NAME AND tc.TABLE_SCHEMA = kcu.TABLE_SCHEMA "
                        + "WHERE tc.TABLE_SCHEMA = ? "
                        + "GROUP BY tc.TABLE_NAME, tc.CONSTRAINT_NAME, tc.CONSTRAINT_TYPE, "
                        + "         kcu.REFERENCED_TABLE_NAME, kcu.REFERENCED_COLUMN_NAME "
                        + "ORDER BY tc.TABLE_NAME, tc.CONSTRAINT_TYPE", db);

        List<Map<String, Object>> indexes = jdbc.queryForList(
                "SELECT TABLE_NAME AS tableName, INDEX_NAME AS indexName, "
                        + "       GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS columns, "
                        + "       IF(NON_UNIQUE = 0, '唯一', '普通') AS uniqueness, "
                        + "       INDEX_TYPE AS indexType "
                        + "FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = ? "
                        + "GROUP BY TABLE_NAME, INDEX_NAME, NON_UNIQUE, INDEX_TYPE "
                        + "ORDER BY TABLE_NAME, INDEX_NAME", db);

        List<Map<String, Object>> checks = jdbc.queryForList(
                "SELECT tc.TABLE_NAME AS tableName, cc.CONSTRAINT_NAME AS constraintName, "
                        + "       cc.CHECK_CLAUSE AS clause "
                        + "FROM information_schema.TABLE_CONSTRAINTS tc "
                        + "JOIN information_schema.CHECK_CONSTRAINTS cc "
                        + "  ON tc.CONSTRAINT_NAME = cc.CONSTRAINT_NAME AND tc.CONSTRAINT_SCHEMA = cc.CONSTRAINT_SCHEMA "
                        + "WHERE tc.TABLE_SCHEMA = ? AND tc.CONSTRAINT_TYPE = 'CHECK'", db);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("database", db);
        data.put("constraints", keys);
        data.put("indexes", indexes);
        data.put("checks", checks);
        return ApiResponse.ok(data);
    }
}
