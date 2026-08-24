package org.clinic.pharmacy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

// 待发药处方视图对象：联查医生姓名、患者姓名、药品明细
@Data
public class PendingPrescriptionVO {
    private Long prescriptionId;
    private String doctorName;
    private String patientName;
    private List<DrugItemVO> drugs;

    @Data
    public static class DrugItemVO {
        private String drugName;
        private BigDecimal dosage;
        private String frequency;
        private Integer days;
    }
}
