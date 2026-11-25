package org.example.dbex.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 骨架自检接口：验证 Web 层、JdbcTemplate 与数据库连通性。
 * 该接口在正式功能完成后仍保留，可用于实验报告的「环境验证」截图。
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("time", LocalDateTime.now().toString());
        result.put("app", "db-ex");
        try {
            Integer stu = jdbc.queryForObject("SELECT COUNT(*) FROM Student", Integer.class);
            Integer crs = jdbc.queryForObject("SELECT COUNT(*) FROM Course", Integer.class);
            Integer sc = jdbc.queryForObject("SELECT COUNT(*) FROM SC", Integer.class);
            String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
            String ver = jdbc.queryForObject("SELECT VERSION()", String.class);

            result.put("status", "UP");
            result.put("database", db);
            result.put("mysqlVersion", ver);
            result.put("studentCount", stu);
            result.put("courseCount", crs);
            result.put("enrollmentCount", sc);
        } catch (Exception e) {
            result.put("status", "DOWN");
            // 递归展开 cause 链，便于定位根因
            StringBuilder sb = new StringBuilder();
            Throwable t = e;
            int depth = 0;
            while (t != null && depth < 6) {
                sb.append(t.getClass().getSimpleName())
                  .append(": ").append(t.getMessage()).append("  <<  ");
                t = t.getCause();
                depth++;
            }
            result.put("error", sb.toString());
        }
        return result;
    }
}
