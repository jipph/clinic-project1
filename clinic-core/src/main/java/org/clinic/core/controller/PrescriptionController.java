package org.clinic.core.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.common.util.JwtUtil;
import org.clinic.core.dto.CreatePrescriptionRequest;
import org.clinic.core.entity.Prescription;
import org.clinic.core.service.PrescriptionService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RequireRole({"DOCTOR","ADMIN"})
@RequiredArgsConstructor
@RequestMapping("/api/prescriptions")
@RestController
public class PrescriptionController {
    private final PrescriptionService prescriptionService;
    private final JwtUtil jwtUtil;

    @PostMapping
    public Result<?> create(@RequestHeader("Authorization") String authHeader,
            @RequestBody CreatePrescriptionRequest request){
        String token = authHeader.substring(7);
        Long doctorId = Long.valueOf(jwtUtil.getUserId(token));
        Prescription prescription = new Prescription();
        prescription.setAdmissionId(request.getAdmissionId());
        prescription.setDossierId(request.getDossierId());
        prescription.setDoctorId(doctorId);
        prescriptionService.createPrescription(prescription,request.getDrugs());
        return Result.ok("处方创建成功");
    }
    @GetMapping
    public Result<List<Prescription>> listAll(){
        return Result.ok(prescriptionService.listAll());
    }

    @RequireRole({"PHARMACIST", "ADMIN"})
    @GetMapping("/pending")
    public Result<List<Prescription>> pending(){
        return Result.ok(prescriptionService.getPendingList());
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> getById(@PathVariable Long id){
        return Result.ok(prescriptionService.getById(id));
    }


}
