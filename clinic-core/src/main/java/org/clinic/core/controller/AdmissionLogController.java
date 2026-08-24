package org.clinic.core.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.common.util.JwtUtil;
import org.clinic.core.entity.AdmissionLog;
import org.clinic.core.service.AdmissionLogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequireRole({"DOCTOR","ADMIN"})
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/admissions")
public class AdmissionLogController {
    private final AdmissionLogService admissionLogService;
    private final JwtUtil jwtUtil;

    //创建接诊
    @PostMapping
    public Result<?> create(@RequestHeader("Authorization") String authHeader, @RequestBody AdmissionLog admission){
        String token = authHeader.substring(7);
        Long doctorId = Long.valueOf(jwtUtil.getUserId(token));
        admissionLogService.createAdmission(admission,doctorId);
        return Result.ok("接诊创建成功");
    }

    //查询接诊
    @GetMapping
    public Result<List<AdmissionLog>> list(@RequestParam Long patientId){
        return Result.ok(admissionLogService.listByPatient(patientId));
    }
}
