package org.clinic.pharmacy.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.pharmacy.entity.Drug;
import org.clinic.pharmacy.service.DrugService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequireRole({"DOCTOR", "PHARMACIST", "ADMIN"})
@RestController
@RequestMapping("/api/drugs")
@RequiredArgsConstructor
public class DrugController {

    private final DrugService drugService;

    @GetMapping
    public Result<List<Drug>> listAll(@RequestParam (required = false) String keyword) {
        return Result.ok(drugService.listAll(keyword));
    }

    @GetMapping("/{id}")
    public Result<Drug> getById(@PathVariable Long id) {
        return Result.ok(drugService.getById(id));
    }

    @RequireRole({"PHARMACIST", "ADMIN"})
    @PostMapping
    public Result<?> save(@RequestBody Drug drug) {
        drugService.saveDrug(drug);
        return Result.ok("新增成功");
    }

    @RequireRole({"PHARMACIST", "ADMIN"})
    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody Drug drug) {
        drug.setId(id);
        drugService.updateDrug(drug);
        return Result.ok("更新成功");
    }

    @RequireRole({"PHARMACIST", "ADMIN"})
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        drugService.deleteDrug(id);
        return Result.ok("删除成功");
    }
}
