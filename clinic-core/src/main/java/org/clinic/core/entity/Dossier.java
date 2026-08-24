package org.clinic.core.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("dossier")
public class Dossier {
    @TableId(type = IdType.AUTO)
    private Long id;                // 主键，自增

    private Long admissionId;       // 接诊ID，对应 admission_log 表
    private Long patientId;         // 患者ID，对应 patient 表
    private String diagnosis;       // 诊断结果
    private String treatment;       // 处理意见

    @TableLogic
    private Integer deleted;        // 逻辑删除：0=未删 1=已删（合规要求，不可物理删除）

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
