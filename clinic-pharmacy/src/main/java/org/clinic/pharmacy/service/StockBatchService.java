package org.clinic.pharmacy.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.clinic.pharmacy.entity.StockBatch;
import org.clinic.pharmacy.mapper.StockBatchMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StockBatchService {
    private final StockBatchMapper stockBatchMapper;
    private final RedisTemplate<String,Object> redisTemplate;
    //药品入库要设置过期预警
    public void stockIn(StockBatch stockBatch){
        stockBatchMapper.insert(stockBatch);
        Long expireMillis = stockBatch.getExpireDate()
                .atStartOfDay()
                .toInstant(java.time.ZoneOffset.ofHours(8))
                .toEpochMilli();
        redisTemplate.opsForZSet().add("stock:expiring",stockBatch.getId().toString(),expireMillis);
    }
    //查药品批次
    public List<StockBatch> listByDrug(Long drugId) {
        LambdaQueryWrapper<StockBatch> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StockBatch::getDrugId, drugId);
        return stockBatchMapper.selectList(wrapper);  // selectList 不是 selectOne
    }

    //查N天内过期
    public List<StockBatch> listExpiring(int days){
        Long now = System.currentTimeMillis();
        Long future = now+days*24L*60*60*1000;
        Set<Object> ids = redisTemplate.opsForZSet().rangeByScore("stock:expiring",now,future);
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> idList = ids.stream().map(o->Long.valueOf(o.toString())).toList();
        return idList.isEmpty()?List.of():stockBatchMapper.selectBatchIds(idList);
    }
}
