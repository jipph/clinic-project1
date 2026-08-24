package org.clinic.pharmacy.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.pharmacy.dto.PendingPrescriptionVO;
import org.clinic.pharmacy.service.DispenseService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequireRole({"PHARMACIST", "ADMIN"})
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/dispense")
public class DispenseController {
    private final DispenseService dispenseService;

    // 查待发药处方（含医生姓名、患者姓名、药品明细）
    @GetMapping("/pending")
    public Result<List<PendingPrescriptionVO>> pending() {
        return Result.ok(dispenseService.getPendingList());
    }

    @PostMapping("/{prescriptionId}")
    public Result<?> confirmDispense(@PathVariable Long prescriptionId){
        dispenseService.confirmDispense(prescriptionId);
        return Result.ok("发药成功");
    }
}
