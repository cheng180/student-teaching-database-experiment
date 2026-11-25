package org.example.dbex.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.dbex.model.Student;

import java.util.List;

/**
 * 学生表 Mapper。
 *
 * 继承 BaseMapper 后直接获得单表 CRUD 能力（insert / updateById /
 * deleteById / selectById / selectList / selectCount ...），无需再手写 SQL。
 *
 * 多表关联与聚合统计仍用 @Select 显式声明，保证 SQL 可读、可写进实验报告。
 */
@Mapper
public interface StudentMapper extends BaseMapper<Student> {

    /**
     * 条件查询 + 选课门数统计。
     * 用相关子查询统计门数，避免 JOIN 造成一对多行重复。
     */
    @Select("""
            <script>
            SELECT s.Sno   AS sno,
                   s.Sname AS sname,
                   s.Ssex  AS ssex,
                   s.Sage  AS sage,
                   s.Sdept AS sdept,
                   (SELECT COUNT(*) FROM SC WHERE SC.Sno = s.Sno) AS course_count
            FROM Student s
            <where>
                <if test="keyword != null and keyword != ''">
                    AND (s.Sno LIKE CONCAT('%', #{keyword}, '%')
                         OR s.Sname LIKE CONCAT('%', #{keyword}, '%'))
                </if>
                <if test="dept != null and dept != ''">
                    AND s.Sdept = #{dept}
                </if>
            </where>
            ORDER BY s.Sno
            </script>
            """)
    List<Student> searchWithCourseCount(@Param("keyword") String keyword,
                                        @Param("dept") String dept);

    /** 全部院系（去重），用于筛选下拉框 */
    @Select("SELECT DISTINCT Sdept FROM Student WHERE Sdept IS NOT NULL ORDER BY Sdept")
    List<String> listDepts();
}
