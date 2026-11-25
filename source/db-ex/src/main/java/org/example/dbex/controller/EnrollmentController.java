package org.example.dbex.controller;

import org.example.dbex.config.ApiResponse;
import org.example.dbex.service.CourseMsService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 选课与成绩管理接口。
 * SC 表复合主键 (Sno, Cno)，同一学生同一课程不可重复选；
 * 成绩受 CHECK (0..100) 约束。
 */
@RestController
@RequestMapping("/api/enrollments")
public class EnrollmentController {

    private final CourseMsService service;

    public EnrollmentController(CourseMsService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse list(@RequestParam(required = false) String keyword,
                            @RequestParam(required = false) String cno,
                            @RequestParam(required = false) Boolean onlyUngraded) {
        return ApiResponse.ok(service.listEnrollments(keyword, cno, onlyUngraded));
    }

    /** 选课：body 传 { sno, cno, grade } */
    @PostMapping
    public ApiResponse add(@RequestBody Map<String, Object> body) {
        String sno = str(body.get("sno"));
        String cno = str(body.get("cno"));
        Integer grade = num(body.get("grade"));
        service.addEnrollment(sno, cno, grade);
        return ApiResponse.ok("选课成功", null);
    }

    /** 录入/修改成绩 */
    @PutMapping("/{sno}/{cno}")
    public ApiResponse updateGrade(@PathVariable String sno,
                                   @PathVariable String cno,
                                   @RequestBody Map<String, Object> body) {
        service.updateGrade(sno, cno, num(body.get("grade")));
        return ApiResponse.ok("成绩已更新", null);
    }

    /** 退课 */
    @DeleteMapping("/{sno}/{cno}")
    public ApiResponse delete(@PathVariable String sno, @PathVariable String cno) {
        service.deleteEnrollment(sno, cno);
        return ApiResponse.ok("已退课", null);
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o).trim();
    }

    private Integer num(Object o) {
        if (o == null) {
            return null;
        }
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) {
            return null;
        }
        return Integer.valueOf(s);
    }
}
