package org.example.dbex.controller;

import org.example.dbex.config.ApiResponse;
import org.example.dbex.service.CourseMsService;
import org.springframework.web.bind.annotation.*;

/**
 * 统计分析接口：仪表盘概览、院系统计、课程统计、成绩分布、排名。
 * 这些查询覆盖了 GROUP BY、聚合函数、CASE 表达式、HAVING、自连接等 SQL 特性。
 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final CourseMsService service;

    public StatsController(CourseMsService service) {
        this.service = service;
    }

    /** 仪表盘概览数字 */
    @GetMapping("/summary")
    public ApiResponse summary() {
        return ApiResponse.ok(service.summary());
    }

    /** 各院系人数与平均分 */
    @GetMapping("/by-dept")
    public ApiResponse byDept() {
        return ApiResponse.ok(service.statsByDept());
    }

    /** 各课程选课人数与分数统计 */
    @GetMapping("/by-course")
    public ApiResponse byCourse() {
        return ApiResponse.ok(service.statsByCourse());
    }

    /** 成绩分段分布 */
    @GetMapping("/grade-distribution")
    public ApiResponse gradeDistribution() {
        return ApiResponse.ok(service.gradeDistribution());
    }

    /** 平均分排名前 N */
    @GetMapping("/top-students")
    public ApiResponse topStudents(@RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(service.topStudents(limit));
    }
}
