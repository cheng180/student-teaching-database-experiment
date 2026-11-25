package org.example.dbex.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 课程实体，对应 ex-2.Course 表。
 *
 * MyBatis-Plus 映射同 Student；cpname / studentCount 为连表查询与统计字段，
 * 用 @TableField(exist = false) 排除，避免 MP 在 INSERT/UPDATE 时误拼列名。
 *
 * 表级完整性约束：
 *   Cno 主键、Cname NOT NULL、Ccredit CHECK(1..10)、
 *   Cpno 自引用外键 → Course(Cno)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("Course")
public class Course {

    @NotBlank(message = "课程号不能为空")
    @Size(max = 5, message = "课程号长度不能超过 5")
    @TableId(value = "Cno", type = IdType.INPUT)
    private String cno;

    @NotBlank(message = "课程名不能为空")
    @Size(max = 40, message = "课程名长度不能超过 40")
    @TableField("Cname")
    private String cname;

    @Min(value = 1, message = "学分不能小于 1")
    @Max(value = 10, message = "学分不能大于 10")
    @TableField("Ccredit")
    private Integer ccredit;

    /** 先修课程号，可为空（表示无先修课） */
    @TableField("Cpno")
    private String cpno;

    /** 先修课名称（自连接查询结果，非表列） */
    @TableField(exist = false)
    private String cpname;

    /** 选课人数（关联统计，非表列） */
    @TableField(exist = false)
    private Integer studentCount;
}
