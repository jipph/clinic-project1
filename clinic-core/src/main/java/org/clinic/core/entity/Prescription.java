package org.clinic.core.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("prescription")
public class Prescription {
    @TableId(type = IdType.AUTO)
    private Long id;                // 主键，自增

    private Long admissionId;       // 接诊ID，对应 admission_log 表
    private Long dossierId;         // 病历ID，对应 dossier 表
    private Long doctorId;          // 医生ID，对应 user 表
    private String status;          // 状态：PENDING 待发药 / DISPENSED 已发药

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
