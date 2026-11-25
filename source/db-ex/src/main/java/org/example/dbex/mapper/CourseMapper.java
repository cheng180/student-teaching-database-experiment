package org.example.dbex.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.dbex.model.Course;

import java.util.List;

/**
 * 课程表 Mapper。
 *
 * Course.Cpno 是自引用外键（先修课指向本表 Cno），
 * 列表查询需要自连接取先修课名称——这类查询用 @Select 显式写。
 */
@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /**
     * 课程列表：自连接取先修课名 + 子查询统计选课人数。
     */
    @Select("""
            <script>
            SELECT c.Cno     AS cno,
                   c.Cname   AS cname,
                   c.Ccredit AS ccredit,
                   c.Cpno    AS cpno,
                   p.Cname   AS cpname,
                   (SELECT COUNT(*) FROM SC WHERE SC.Cno = c.Cno) AS student_count
            FROM Course c
            LEFT JOIN Course p ON c.Cpno = p.Cno
            <where>
                <if test="keyword != null and keyword != ''">
                    AND (c.Cno LIKE CONCAT('%', #{keyword}, '%')
                         OR c.Cname LIKE CONCAT('%', #{keyword}, '%'))
                </if>
            </where>
            ORDER BY c.Cno
            </script>
            """)
    List<Course> searchWithDetail(@Param("keyword") String keyword);

    /** 下拉框用：只取课程号与名称 */
    @Select("SELECT Cno AS cno, Cname AS cname FROM Course ORDER BY Cno")
    List<Course> listSimple();

    /** 是否有其它课程把它当先修课（自引用外键的删除前检查） */
    @Select("SELECT COUNT(*) FROM Course WHERE Cpno = #{cno}")
    int countDependents(@Param("cno") String cno);

    /** 该课程的选课人数 */
    @Select("SELECT COUNT(*) FROM SC WHERE Cno = #{cno}")
    int countEnrollments(@Param("cno") String cno);
}
