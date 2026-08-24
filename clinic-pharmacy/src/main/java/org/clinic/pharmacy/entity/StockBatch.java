package org.clinic.pharmacy.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("stock_batch")
public class StockBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long drugId;
    private String batchNo;
    private Integer quantity;
    private LocalDate expireDate;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
