package org.clinic.core.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.clinic.common.exception.BizException;
import org.clinic.core.entity.Patient;
import org.clinic.core.mapper.PatientMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class PatientService {

    private final PatientMapper patientMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    // 分页 + 模糊查询（带 Redis 缓存）
    public IPage<Patient> listPatients(int page, int size, String keyword) {
        String cacheKey = "patient:search:" + (keyword != null ? keyword : "") + ":" + page;

        // 1. 先查 Redis
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            List<Patient> records = (List<Patient>) cached;
            Page<Patient> result = new Page<>(page, size);
            result.setRecords(records);
            return result;
        }

        // 2. 查 MySQL
        LambdaQueryWrapper<Patient> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            wrapper.like(Patient::getName, keyword)
                   .or()
                   .like(Patient::getPhone, keyword);
        }
        Page<Patient> result = patientMapper.selectPage(new Page<>(page, size), wrapper);

        // 3. 写入 Redis（TTL 5 分钟）
        redisTemplate.opsForValue().set(cacheKey, result.getRecords(), 5, TimeUnit.MINUTES);

        return result;
    }

    // 查单个
    public Patient getById(Long id) {
        Patient patient = patientMapper.selectById(id);
        if (patient == null) {
            throw new BizException("患者不存在");
        }
        return patient;
    }

    // 按姓名 + 电话精确查询（接诊时判断患者是否存在）
    public Patient checkByNameAndPhone(String name, String phone) {
        LambdaQueryWrapper<Patient> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Patient::getName, name)
               .eq(Patient::getPhone, phone)
               .last("LIMIT 1");   // 限制只查一条，避免同名同电话重复时 selectOne 报错
        return patientMapper.selectOne(wrapper);   // 不存在返回 null
    }

    // 新增（清缓存）
    public void savePatient(Patient patient) {
        if (patient.getName() == null || patient.getName().trim().isEmpty()) {
            throw new BizException("患者姓名不能为空");
        }
        patientMapper.insert(patient);
        clearSearchCache();
    }

    // 更新（清缓存）
    public void updatePatient(Patient patient) {
        Patient exist = patientMapper.selectById(patient.getId());
        if (exist == null) {
            throw new BizException("患者不存在");
        }
        patientMapper.updateById(patient);
        clearSearchCache();
    }

    // 逻辑删除（清缓存）
    public void deletePatient(Long id) {
        Patient exist = patientMapper.selectById(id);
        if (exist == null) {
            throw new BizException("患者不存在");
        }
        patientMapper.deleteById(id);
        clearSearchCache();
    }

    private void clearSearchCache() {
        Set<String> keys = redisTemplate.keys("patient:search:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
