package org.clinic.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("report_daily")
public class ReportDaily {
    @TableId(type = IdType.AUTO)
    private Long id;
    private LocalDate reportDate;
    private BigDecimal totalRevenue;
    private Integer admissionCount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
