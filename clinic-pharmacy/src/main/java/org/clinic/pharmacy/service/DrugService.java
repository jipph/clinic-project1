package org.clinic.pharmacy.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.clinic.common.exception.BizException;
import org.clinic.pharmacy.entity.Drug;
import org.clinic.pharmacy.mapper.DrugMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class DrugService {

    private final DrugMapper drugMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    // 查全部（Redis Hash 缓存）或按关键字搜索
    public List<Drug> listAll(String keyword) {

        // 有关键字：模糊搜索（不走缓存）
        if (keyword != null && !keyword.trim().isEmpty()) {
            LambdaQueryWrapper<Drug> wrapper = new LambdaQueryWrapper<>();
            wrapper.like(Drug::getName, keyword)
                   .or()
                   .like(Drug::getManufacturer, keyword);
            return drugMapper.selectList(wrapper);
        }

        // 无关键字：查全部（Redis Hash 缓存）
        Map<Object, Object> cached = redisTemplate.opsForHash().entries("drug:cache");
        if (!cached.isEmpty()) {
            return cached.values().stream()
                    .map(v -> (Drug) v)
                    .toList();
        }

        // 2. 未命中：查 MySQL
        List<Drug> drugs = drugMapper.selectList(null);

        // 3. 写入 Redis Hash
        Map<String, Drug> hash = new HashMap<>();
        for (Drug d : drugs) {
            hash.put(d.getId().toString(), d);
        }
        redisTemplate.opsForHash().putAll("drug:cache", hash);
        redisTemplate.expire("drug:cache", 30, TimeUnit.MINUTES);

        return drugs;
    }

    // 查单个
    public Drug getById(Long id) {
        Drug drug = drugMapper.selectById(id);
        if (drug == null) {
            throw new BizException("药品不存在");
        }
        return drug;
    }

    // 新增
    public void saveDrug(Drug drug) {
        if (drug.getName() == null || drug.getName().trim().isEmpty()) {
            throw new BizException("药品名称不能为空");
        }
        drugMapper.insert(drug);
        clearDrugCache();
    }

    // 更新
    public void updateDrug(Drug drug) {
        Drug exist = drugMapper.selectById(drug.getId());
        if (exist == null) {
            throw new BizException("药品不存在");
        }
        drugMapper.updateById(drug);
        clearDrugCache();
    }

    // 删除
    public void deleteDrug(Long id) {
        Drug exist = drugMapper.selectById(id);
        if (exist == null) {
            throw new BizException("药品不存在");
        }
        drugMapper.deleteById(id);
        clearDrugCache();
    }

    // 清除药品缓存
    private void clearDrugCache() {
        redisTemplate.delete("drug:cache");
    }
}
