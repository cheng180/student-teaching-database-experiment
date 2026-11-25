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
 * 学生实体，对应 ex-2.Student 表。
 *
 * MyBatis-Plus 映射：
 *   @TableName     指定表名（库名含连字符 ex-2，此处只写表名）
 *   @TableId       主键为学号，字符串类型用 INPUT（由业务赋值，不自增）
 *   @TableField    显式声明列名，避免列名大小写（Sno/Sname）带来的推断歧义
 *   exist = false  标记非表字段，MP 不会把它们拼进 SQL
 *
 * 表级完整性约束（见 resources/sql/schema.sql）：
 *   Sno 主键、Sname 唯一、Ssex CHECK('男','女')、Sage CHECK(15..60)
 * 下面同时叠加 Bean Validation，形成「应用层前置校验 + 数据库层兜底」双保险。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("Student")
public class Student {

    @NotBlank(message = "学号不能为空")
    @Size(max = 8, message = "学号长度不能超过 8")
    @Pattern(regexp = "^[A-Za-z0-9]+$", message = "学号只能是字母或数字")
    @TableId(value = "Sno", type = IdType.INPUT)
    private String sno;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 20, message = "姓名长度不能超过 20")
    @TableField("Sname")
    private String sname;

    @Pattern(regexp = "^(男|女)$", message = "性别只能是男或女")
    @TableField("Ssex")
    private String ssex;

    @Min(value = 15, message = "年龄不能小于 15")
    @Max(value = 60, message = "年龄不能大于 60")
    @TableField("Sage")
    private Integer sage;

    @NotBlank(message = "院系不能为空")
    @Size(max = 20, message = "院系名称长度不能超过 20")
    @TableField("Sdept")
    private String sdept;

    /** 选课门数（关联统计字段，非表列） */
    @TableField(exist = false)
    private Integer courseCount;
}
