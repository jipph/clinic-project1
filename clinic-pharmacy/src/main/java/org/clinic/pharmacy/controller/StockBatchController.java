package org.clinic.pharmacy.controller;

import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.dto.Result;
import org.clinic.pharmacy.entity.StockBatch;
import org.clinic.pharmacy.service.StockBatchService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequireRole({"PHARMACIST", "ADMIN"})
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockBatchController {

    private final StockBatchService stockBatchService;

    // 入库
    @PostMapping("/in")
    public Result<?> stockIn(@RequestBody StockBatch stockBatch) {
        stockBatchService.stockIn(stockBatch);
        return Result.ok("入库成功");
    }

    // 查某药品的批次
    @GetMapping("/drug/{drugId}")
    public Result<List<StockBatch>> listByDrug(@PathVariable Long drugId) {
        return Result.ok(stockBatchService.listByDrug(drugId));
    }

    // 查 N 天内到期批次
    @GetMapping("/expiring")
    public Result<List<StockBatch>> listExpiring(@RequestParam(defaultValue = "30") int days) {
        return Result.ok(stockBatchService.listExpiring(days));
    }
}
