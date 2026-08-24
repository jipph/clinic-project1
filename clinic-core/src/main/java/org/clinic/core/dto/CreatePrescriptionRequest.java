package org.clinic.core.dto;

import lombok.Data;
import org.clinic.core.entity.PrescriptionDrug;

import java.util.List;

@Data
public class CreatePrescriptionRequest {
    private Long admissionId;
    private Long dossierId;
    private List<PrescriptionDrug> drugs;
}
