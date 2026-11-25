package org.example.dbex.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.dbex.model.Enrollment;

import java.util.List;
import java.util.Map;

/**
 * 选课表（SC）Mapper。
 *
 * SC 为复合主键 (Sno, Cno)，BaseMapper 的 selectById/updateById 无法定位，
 * 因此按主键操作的部分用 @Select/@Update/@Delete 显式声明。
 * 单表 insert 仍可直接用 BaseMapper.insert()。
 */
@Mapper
public interface EnrollmentMapper extends BaseMapper<Enrollment> {

    /** 选课明细（三表 JOIN），支持按学号/姓名模糊、课程、是否已录入成绩过滤 */
    @Select("""
            <script>
            SELECT sc.Sno   AS sno,
                   sc.Cno   AS cno,
                   sc.Grade AS grade,
                   s.Sname AS sname,
                   s.Sdept AS sdept,
                   c.Cname AS cname,
                   c.Ccredit AS ccredit
            FROM SC sc
            JOIN Student s ON sc.Sno = s.Sno
            JOIN Course  c ON sc.Cno = c.Cno
            <where>
                <if test="keyword != null and keyword != ''">
                    AND (sc.Sno LIKE CONCAT('%', #{keyword}, '%')
                         OR s.Sname LIKE CONCAT('%', #{keyword}, '%'))
                </if>
                <if test="cno != null and cno != ''">
                    AND sc.Cno = #{cno}
                </if>
                <if test="onlyUngraded != null and onlyUngraded">
                    AND sc.Grade IS NULL
                </if>
            </where>
            ORDER BY sc.Sno, sc.Cno
            </script>
            """)
    List<Enrollment> searchDetail(@Param("keyword") String keyword,
                                  @Param("cno") String cno,
                                  @Param("onlyUngraded") Boolean onlyUngraded);

    /** 该学生已选课程数 */
    @Select("SELECT COUNT(*) FROM SC WHERE Sno = #{sno}")
    int countBySno(@Param("sno") String sno);

    /** 按复合主键更新成绩 */
    @Update("UPDATE SC SET Grade = #{grade} WHERE Sno = #{sno} AND Cno = #{cno}")
    int updateGrade(@Param("sno") String sno,
                    @Param("cno") String cno,
                    @Param("grade") Integer grade);

    /** 按复合主键删除 */
    @Delete("DELETE FROM SC WHERE Sno = #{sno} AND Cno = #{cno}")
    int deleteByPk(@Param("sno") String sno, @Param("cno") String cno);

    // ================= 统计分析 =================

    /** 各院系人数与平均分 */
    @Select("""
            SELECT s.Sdept AS dept,
                   COUNT(DISTINCT s.Sno) AS stuCount,
                   ROUND(AVG(sc.Grade), 2) AS avgGrade
            FROM Student s
            LEFT JOIN SC sc ON s.Sno = sc.Sno
            GROUP BY s.Sdept
            ORDER BY stuCount DESC, dept
            """)
    List<Map<String, Object>> statsByDept();

    /** 每门课程的选课人数与分数统计 */
    @Select("""
            SELECT c.Cno AS cno, c.Cname AS cname,
                   COUNT(sc.Sno) AS stuCount,
                   ROUND(AVG(sc.Grade), 2) AS avgGrade,
                   MAX(sc.Grade) AS maxGrade,
                   MIN(sc.Grade) AS minGrade
            FROM Course c
            LEFT JOIN SC sc ON c.Cno = sc.Cno
            GROUP BY c.Cno, c.Cname
            ORDER BY c.Cno
            """)
    List<Map<String, Object>> statsByCourse();

    /** 成绩分段分布 */
    @Select("""
            SELECT CASE
                     WHEN Grade >= 90 THEN '90-100'
                     WHEN Grade >= 80 THEN '80-89'
                     WHEN Grade >= 70 THEN '70-79'
                     WHEN Grade >= 60 THEN '60-69'
                     ELSE '60以下'
                   END AS band,
                   COUNT(*) AS cnt
            FROM SC
            WHERE Grade IS NOT NULL
            GROUP BY band
            ORDER BY band DESC
            """)
    List<Map<String, Object>> gradeDistribution();

    /** 平均分排名前 N（至少 2 门课） */
    @Select("""
            SELECT s.Sno AS sno, s.Sname AS sname, s.Sdept AS sdept,
                   ROUND(AVG(sc.Grade), 2) AS avgGrade,
                   COUNT(*) AS courseCount
            FROM Student s
            JOIN SC sc ON s.Sno = sc.Sno
            WHERE sc.Grade IS NOT NULL
            GROUP BY s.Sno, s.Sname, s.Sdept
            HAVING COUNT(*) >= 2
            ORDER BY avgGrade DESC, s.Sno
            LIMIT #{limit}
            """)
    List<Map<String, Object>> topStudents(@Param("limit") int limit);

    /** 仪表盘概览数字 */
    @Select("""
            SELECT (SELECT COUNT(*) FROM Student) AS studentCount,
                   (SELECT COUNT(*) FROM Course)  AS courseCount,
                   (SELECT COUNT(*) FROM SC)      AS enrollCount,
                   (SELECT ROUND(AVG(Grade), 1) FROM SC WHERE Grade IS NOT NULL) AS avgGrade,
                   (SELECT COUNT(DISTINCT Sdept) FROM Student) AS deptCount,
                   (SELECT COUNT(*) FROM SC WHERE Grade IS NULL) AS ungradedCount
            """)
    Map<String, Object> dashboardSummary();
}
