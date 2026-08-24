package org.clinic.pharmacy.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("drug")
public class Drug {
    @TableId(type = IdType.AUTO)
    private Long id;                // 主键，自增

    private String name;            // 药品名称
    private String specification;   // 规格（如 0.5g×24粒）
    private String unit;            // 单位（盒/瓶/支）
    private String manufacturer;    // 生产厂家

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
