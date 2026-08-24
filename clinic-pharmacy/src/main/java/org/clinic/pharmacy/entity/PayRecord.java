package org.clinic.pharmacy.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("pay_record")
public class PayRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long prescriptionId;
    private BigDecimal amount;
    private String payMethod;
    private String status;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充

}
