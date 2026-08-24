package org.clinic.pharmacy.service;

import lombok.RequiredArgsConstructor;
import org.clinic.common.exception.BizException;
import org.clinic.pharmacy.entity.PayRecord;
import org.clinic.pharmacy.mapper.PayRecordMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class PayRecordService {

    private final PayRecordMapper payRecordMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    // 收费
    public void pay(PayRecord payRecord) {
        payRecord.setStatus("PAID");
        payRecordMapper.insert(payRecord);
        // 写入 Redis 缓存，TTL 1 小时
        redisTemplate.opsForValue().set("pay:" + payRecord.getId(), payRecord, 1, TimeUnit.HOURS);
    }

    // 退费
    public void refund(Long id) {
        PayRecord exist = payRecordMapper.selectById(id);
        if (exist == null) {
            throw new BizException("收费记录不存在");
        }
        exist.setStatus("REFUNDED");
        payRecordMapper.updateById(exist);
        redisTemplate.delete("pay:" + id);
    }

    // 查全部
    public List<PayRecord> listAll() {
        return payRecordMapper.selectList(null);
    }

    // 查单个（先走缓存）
    public PayRecord getById(Long id) {
        Object cached = redisTemplate.opsForValue().get("pay:" + id);
        if (cached != null) {
            return (PayRecord) cached;
        }
        PayRecord payRecord = payRecordMapper.selectById(id);
        if (payRecord == null) {
            throw new BizException("收费记录不存在");
        }
        redisTemplate.opsForValue().set("pay:" + id, payRecord, 1, TimeUnit.HOURS);
        return payRecord;
    }
}
