package org.clinic.core.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("prescription_drug")
public class PrescriptionDrug {
    @TableId(type = IdType.AUTO)
    private Long id;                    // 主键，自增

    private Long prescriptionId;        // 处方ID，对应 prescription 表
    private Long drugId;                // 药品ID，对应 drug 表
    private java.math.BigDecimal dosage; // 单次剂量
    private String frequency;           // 频次（如 tid=每日三次）
    private Integer days;               // 天数

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

}
