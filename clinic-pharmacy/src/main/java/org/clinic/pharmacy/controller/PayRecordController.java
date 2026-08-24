package org.clinic.pharmacy.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.pharmacy.entity.PayRecord;
import org.clinic.pharmacy.service.PayRecordService;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RequireRole({"PHARMACIST", "ADMIN"})
@RestController
@RequestMapping("/api/pay")
@RequiredArgsConstructor
public class PayRecordController {

    private final PayRecordService payRecordService;

    // 收费
    @PostMapping
    public Result<?> pay(@RequestBody PayRecord payRecord) {
        payRecordService.pay(payRecord);
        return Result.ok("收费成功");
    }

    // 退费
    @PutMapping("/{id}/refund")
    public Result<?> refund(@PathVariable Long id) {
        payRecordService.refund(id);
        return Result.ok("退费成功");
    }

    // 查全部
    @GetMapping
    public Result<List<PayRecord>> listAll() {
        return Result.ok(payRecordService.listAll());
    }

    // 查单个
    @GetMapping("/{id}")
    public Result<PayRecord> getById(@PathVariable Long id) {
        return Result.ok(payRecordService.getById(id));
    }
}
