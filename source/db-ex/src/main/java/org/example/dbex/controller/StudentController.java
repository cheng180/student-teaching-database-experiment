package org.example.dbex.controller;

import jakarta.validation.Valid;
import org.example.dbex.config.ApiResponse;
import org.example.dbex.model.Student;
import org.example.dbex.service.CourseMsService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 学生管理接口：查询 / 新增 / 修改 / 删除。
 * 请求体使用 @Valid 触发 Bean Validation，作为完整性约束的第一道防线。
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final CourseMsService service;

    public StudentController(CourseMsService service) {
        this.service = service;
    }

    /** 条件查询：keyword 匹配学号或姓名，dept 精确匹配院系 */
    @GetMapping
    public ApiResponse list(@RequestParam(required = false) String keyword,
                            @RequestParam(required = false) String dept) {
        List<Student> list = service.listStudents(keyword, dept);
        return ApiResponse.ok(list);
    }

    @GetMapping("/{sno}")
    public ApiResponse detail(@PathVariable String sno) {
        return ApiResponse.ok(service.getStudent(sno));
    }

    @PostMapping
    public ApiResponse add(@Valid @RequestBody Student student) {
        service.addStudent(student);
        return ApiResponse.ok("新增成功", student);
    }

    @PutMapping("/{sno}")
    public ApiResponse update(@PathVariable String sno, @Valid @RequestBody Student student) {
        student.setSno(sno);
        service.updateStudent(student);
        return ApiResponse.ok("修改成功", student);
    }

    @DeleteMapping("/{sno}")
    public ApiResponse delete(@PathVariable String sno) {
        return ApiResponse.ok(service.deleteStudent(sno), null);
    }

    /** 院系下拉选项 */
    @GetMapping("/depts")
    public ApiResponse depts() {
        return ApiResponse.ok(service.listDepts());
    }
}
