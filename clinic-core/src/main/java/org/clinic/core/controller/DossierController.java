package org.clinic.core.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.core.entity.Dossier;
import org.clinic.core.service.DossierService;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RequireRole({"DOCTOR","ADMIN"})
@RestController
@RequestMapping("/api/dossiers")
@RequiredArgsConstructor
public class DossierController {

    private final DossierService dossierService;

    // 根据接诊ID查病历
    @GetMapping
    public Result<Dossier> getByAdmission(@RequestParam Long admissionId) {
        return Result.ok(dossierService.getByAdmissionId(admissionId));
    }

    // 查患者历史病历
    @GetMapping("/patient/{patientId}")
    public Result<List<Dossier>> listByPatient(@PathVariable Long patientId) {
        return Result.ok(dossierService.listByPatient(patientId));
    }

    // 创建病历
    @PostMapping
    public Result<?> save(@RequestBody Dossier dossier) {
        dossierService.saveDossier(dossier);
        return Result.ok("病历创建成功");
    }

    // 更新病历
    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody Dossier dossier) {
        dossier.setId(id);
        dossierService.updateDossier(dossier);
        return Result.ok("病历更新成功");
    }

    // 逻辑删除
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        dossierService.deleteDossier(id);
        return Result.ok("病历删除成功");
    }
}
