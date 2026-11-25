package org.example.dbex.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.example.dbex.config.BusinessException;
import org.example.dbex.mapper.CourseMapper;
import org.example.dbex.mapper.EnrollmentMapper;
import org.example.dbex.mapper.StudentMapper;
import org.example.dbex.model.Course;
import org.example.dbex.model.Enrollment;
import org.example.dbex.model.Student;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 教务系统业务层（基于 MyBatis-Plus）。
 *
 * 职责：
 *   1. 写库前做业务规则校验，给出比数据库报错更友好的提示；
 *   2. @Transactional 保证跨表操作原子性；
 *   3. 三层完整性防线：前端校验 → Bean Validation → 数据库约束。
 *
 * 数据访问分工：
 *   - 单表增删改查：BaseMapper 自动生成的 insert / updateById / deleteById / selectById
 *   - 条件查询：Wrappers.lambdaQuery() 条件构造器（类型安全，防拼写错误）
 *   - 多表 JOIN 与聚合统计：Mapper 中用 @Select 显式声明的 SQL
 */
@Service
public class CourseMsService {

    private final StudentMapper studentMapper;
    private final CourseMapper courseMapper;
    private final EnrollmentMapper enrollmentMapper;

    public CourseMsService(StudentMapper studentMapper,
                           CourseMapper courseMapper,
                           EnrollmentMapper enrollmentMapper) {
        this.studentMapper = studentMapper;
        this.courseMapper = courseMapper;
        this.enrollmentMapper = enrollmentMapper;
    }

    // ==================== 学生 ====================

    public List<Student> listStudents(String keyword, String dept) {
        return studentMapper.searchWithCourseCount(keyword, dept);
    }

    public Student getStudent(String sno) {
        // selectById 由 BaseMapper 自动生成，主键取自 @TableId("Sno")
        Student s = studentMapper.selectById(sno);
        if (s == null) {
            throw new BusinessException("学生不存在：" + sno);
        }
        return s;
    }

    public void addStudent(Student s) {
        if (studentMapper.selectById(s.getSno()) != null) {
            throw new BusinessException("学号已存在：" + s.getSno());
        }
        // 唯一性前置校验：用条件构造器，避免手写 SQL
        Long dup = studentMapper.selectCount(
                Wrappers.<Student>lambdaQuery().eq(Student::getSname, s.getSname()));
        if (dup != null && dup > 0) {
            throw new BusinessException("姓名已存在（UNIQUE 约束）：" + s.getSname());
        }
        studentMapper.insert(s);
    }

    public void updateStudent(Student s) {
        if (studentMapper.selectById(s.getSno()) == null) {
            throw new BusinessException("学生不存在：" + s.getSno());
        }
        Long dup = studentMapper.selectCount(
                Wrappers.<Student>lambdaQuery()
                        .eq(Student::getSname, s.getSname())
                        .ne(Student::getSno, s.getSno()));
        if (dup != null && dup > 0) {
            throw new BusinessException("姓名已被其他学生占用（UNIQUE 约束）：" + s.getSname());
        }
        studentMapper.updateById(s);
    }

    /**
     * 删除学生。SC 对 Student 有外键且 ON DELETE CASCADE，
     * 因此会连带删除其选课记录，先统计并提示影响条数。
     */
    @Transactional
    public String deleteStudent(String sno) {
        if (studentMapper.selectById(sno) == null) {
            throw new BusinessException("学生不存在：" + sno);
        }
        int sc = enrollmentMapper.countBySno(sno);
        studentMapper.deleteById(sno);
        return sc > 0
                ? "已删除学生 " + sno + "，并级联删除其 " + sc + " 条选课记录"
                : "已删除学生 " + sno;
    }

    // ==================== 课程 ====================

    public List<Course> listCourses(String keyword) {
        return courseMapper.searchWithDetail(keyword);
    }

    public List<Course> listCoursesSimple() {
        return courseMapper.listSimple();
    }

    public void addCourse(Course c) {
        if (courseMapper.selectById(c.getCno()) != null) {
            throw new BusinessException("课程号已存在：" + c.getCno());
        }
        if (c.getCpno() != null && !c.getCpno().isBlank()) {
            if (c.getCpno().equals(c.getCno())) {
                throw new BusinessException("先修课不能指向自身（自引用外键约束）");
            }
            if (courseMapper.selectById(c.getCpno()) == null) {
                throw new BusinessException("先修课程不存在：" + c.getCpno());
            }
        }
        courseMapper.insert(c);
    }

    public void updateCourse(Course c) {
        if (courseMapper.selectById(c.getCno()) == null) {
            throw new BusinessException("课程不存在：" + c.getCno());
        }
        if (c.getCpno() != null && !c.getCpno().isBlank()) {
            if (c.getCpno().equals(c.getCno())) {
                throw new BusinessException("先修课不能指向自身（自引用外键约束）");
            }
            if (courseMapper.selectById(c.getCpno()) == null) {
                throw new BusinessException("先修课程不存在：" + c.getCpno());
            }
        }
        courseMapper.updateById(c);
    }

    @Transactional
    public String deleteCourse(String cno) {
        if (courseMapper.selectById(cno) == null) {
            throw new BusinessException("课程不存在：" + cno);
        }
        int dependents = courseMapper.countDependents(cno);
        if (dependents > 0) {
            throw new BusinessException(
                    "该课程被 " + dependents + " 门课程当作先修课引用，无法删除（外键约束）");
        }
        int sc = courseMapper.countEnrollments(cno);
        courseMapper.deleteById(cno);
        return sc > 0
                ? "已删除课程 " + cno + "，并级联删除 " + sc + " 条选课记录"
                : "已删除课程 " + cno;
    }

    // ==================== 选课 ====================

    public List<Enrollment> listEnrollments(String keyword, String cno, Boolean onlyUngraded) {
        return enrollmentMapper.searchDetail(keyword, cno, onlyUngraded);
    }

    /** 选课：校验学生/课程存在性 + 复合主键去重，事务内写入 */
    @Transactional
    public void addEnrollment(String sno, String cno, Integer grade) {
        if (studentMapper.selectById(sno) == null) {
            throw new BusinessException("学生不存在：" + sno);
        }
        if (courseMapper.selectById(cno) == null) {
            throw new BusinessException("课程不存在：" + cno);
        }
        Long exist = enrollmentMapper.selectCount(
                Wrappers.<Enrollment>lambdaQuery()
                        .eq(Enrollment::getSno, sno)
                        .eq(Enrollment::getCno, cno));
        if (exist != null && exist > 0) {
            throw new BusinessException("该学生已选过此课程（复合主键约束）：" + sno + " / " + cno);
        }
        if (grade != null && (grade < 0 || grade > 100)) {
            throw new BusinessException("成绩必须在 0-100 之间（CHECK 约束）");
        }
        Enrollment entity = new Enrollment();
        entity.setSno(sno);
        entity.setCno(cno);
        entity.setGrade(grade);
        enrollmentMapper.insert(entity);
    }

    public void updateGrade(String sno, String cno, Integer grade) {
        if (grade != null && (grade < 0 || grade > 100)) {
            throw new BusinessException("成绩必须在 0-100 之间（CHECK 约束）");
        }
        int n = enrollmentMapper.updateGrade(sno, cno, grade);
        if (n == 0) {
            throw new BusinessException("选课记录不存在：" + sno + " / " + cno);
        }
    }

    public void deleteEnrollment(String sno, String cno) {
        int n = enrollmentMapper.deleteByPk(sno, cno);
        if (n == 0) {
            throw new BusinessException("选课记录不存在：" + sno + " / " + cno);
        }
    }

    // ==================== 统计 ====================

    public Map<String, Object> summary() {
        return enrollmentMapper.dashboardSummary();
    }

    public List<Map<String, Object>> statsByDept() {
        return enrollmentMapper.statsByDept();
    }

    public List<Map<String, Object>> statsByCourse() {
        return enrollmentMapper.statsByCourse();
    }

    public List<Map<String, Object>> gradeDistribution() {
        return enrollmentMapper.gradeDistribution();
    }

    public List<Map<String, Object>> topStudents(int limit) {
        return enrollmentMapper.topStudents(limit);
    }

    public List<String> listDepts() {
        return studentMapper.listDepts();
    }
}
