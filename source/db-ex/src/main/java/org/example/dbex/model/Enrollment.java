package org.example.dbex.model;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 选课记录，对应 ex-2.SC 表。
 *
 * 注意：SC 是复合主键 (Sno, Cno)。MyBatis-Plus 的 BaseMapper 只支持单一主键，
 * 因此这里不标 @TableId，改用 QueryWrapper 按 (Sno, Cno) 定位记录，
 * 具体见 EnrollmentMapper 与 CourseMsService。
 *
 * 表级完整性约束：
 *   PRIMARY KEY (Sno, Cno)、FOREIGN KEY Sno/Cno 带级联、Grade CHECK(0..100)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("SC")
public class Enrollment {

    @NotBlank(message = "学号不能为空")
    @TableField("Sno")
    private String sno;

    @NotBlank(message = "课程号不能为空")
    @TableField("Cno")
    private String cno;

    @Min(value = 0, message = "成绩不能小于 0")
    @Max(value = 100, message = "成绩不能大于 100")
    @TableField("Grade")
    private Integer grade;

    /** 以下为连表展示字段，非 SC 表列 */
    @TableField(exist = false)
    private String sname;

    @TableField(exist = false)
    private String cname;

    @TableField(exist = false)
    private Integer ccredit;

    @TableField(exist = false)
    private String sdept;
}
