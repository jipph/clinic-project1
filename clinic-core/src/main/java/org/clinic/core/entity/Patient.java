package org.clinic.core.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("patient")
public class Patient {
    @TableId(type = IdType.AUTO)
    private Long id;            // 主键，自增

    private String name;        // 姓名
    private Integer gender;     // 性别：0=女 1=男
    private Integer age;        // 年龄
    private String phone;       // 联系电话
    private String address;     // 地址

    @TableLogic
    private Integer deleted;    // 逻辑删除：0=未删 1=已删

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
