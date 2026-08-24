package org.clinic.core.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.core.entity.Patient;
import org.clinic.core.service.PatientService;
import org.springframework.web.bind.annotation.*;


@RequireRole({"DOCTOR","ADMIN"})
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/patients")
public class PatientController {
    private final PatientService patientService;

    //GET /patients?page=3&size=15&keyword=张
    @GetMapping
    public Result<IPage<Patient>> list(@RequestParam (defaultValue =  "1") int page,
                                       @RequestParam (defaultValue = "10") int size,
                                       @RequestParam(required = false) String keyword){
        return Result.ok(patientService.listPatients(page,size,keyword));
    }

    // 新增
    @PostMapping
    public Result<?> save(@RequestBody Patient patient){
        patientService.savePatient(patient);
        return Result.ok("新增成功");
    }

    // 按姓名+电话精确查询（放 /{id} 前面，避免被截胡）
    @GetMapping("/check")
    public Result<Patient> check(@RequestParam String name, @RequestParam String phone){
        return Result.ok(patientService.checkByNameAndPhone(name, phone));
    }

    //查找单个
    @GetMapping("/{id}")
    public Result<Patient> getById(@PathVariable Long id){
        return Result.ok(patientService.getById(id));
    }

    //更新
    @PutMapping("/{id}")
    public Result<?> updatePatient(@PathVariable Long id,@RequestBody Patient patient){
        patient.setId(id);
        patientService.updatePatient(patient);
        return Result.ok("更新成功");
    }

    @DeleteMapping("/{id}")
    public Result<?> deletePatient(@PathVariable Long id){
        patientService.deletePatient(id);
        return Result.ok("删除成功");
    }
}
