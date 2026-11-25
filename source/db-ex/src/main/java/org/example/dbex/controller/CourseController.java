package org.example.dbex.controller;

import jakarta.validation.Valid;
import org.example.dbex.config.ApiResponse;
import org.example.dbex.model.Course;
import org.example.dbex.service.CourseMsService;
import org.springframework.web.bind.annotation.*;

/**
 * 课程管理接口。
 * 注意 Cpno 是自引用外键（先修课），业务层做了「不能指向自身」的校验。
 */
@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseMsService service;

    public CourseController(CourseMsService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse list(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listCourses(keyword));
    }

    /** 下拉框用：课程号 + 名称 */
    @GetMapping("/simple")
    public ApiResponse simple() {
        return ApiResponse.ok(service.listCoursesSimple());
    }

    @PostMapping
    public ApiResponse add(@Valid @RequestBody Course course) {
        service.addCourse(course);
        return ApiResponse.ok("新增成功", course);
    }

    @PutMapping("/{cno}")
    public ApiResponse update(@PathVariable String cno, @Valid @RequestBody Course course) {
        course.setCno(cno);
        service.updateCourse(course);
        return ApiResponse.ok("修改成功", course);
    }

    @DeleteMapping("/{cno}")
    public ApiResponse delete(@PathVariable String cno) {
        return ApiResponse.ok(service.deleteCourse(cno), null);
    }
}
