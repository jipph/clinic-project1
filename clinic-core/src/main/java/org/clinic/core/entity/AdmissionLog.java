package org.clinic.core.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("admission_log")
public class AdmissionLog {

    @TableId(type=IdType.AUTO)
    private Long id;                // 主键，自增

    private Long patientId;         // 患者ID，对应 patient 表
    private Long doctorId;          // 医生ID，对应 user 表
    private String chiefComplaint;  // 主诉（病人自述症状）
    private LocalDateTime visitTime; // 就诊时间

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;    // 创建时间，自动填充

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;    // 更新时间，自动填充
}
