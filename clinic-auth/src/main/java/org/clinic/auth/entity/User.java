package org.clinic.auth.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {
    // 自增主键，插入时由数据库生成
    @TableId(type = IdType.AUTO)
    private Long id;            // 主键，自增

    private String phone;       // 手机号（登录账号）
    private String name;        // 姓名
    private String role;        // 角色：DOCTOR 医生 / PHARMACIST 药房 / ADMIN 管理员
    private String password;    // 密码（BCrypt 加密存储）

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
