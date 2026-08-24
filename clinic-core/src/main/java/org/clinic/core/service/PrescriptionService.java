package org.clinic.core.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.clinic.common.config.RabbitMQConfig;
import org.clinic.common.exception.BizException;
import org.clinic.core.entity.Prescription;
import org.clinic.core.entity.PrescriptionDrug;
import org.clinic.core.mapper.PrescriptionDrugMapper;
import org.clinic.core.mapper.PrescriptionMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PrescriptionService {
    private final RabbitTemplate rabbitTemplate;
    private final PrescriptionMapper prescriptionMapper;
    private final PrescriptionDrugMapper prescriptionDrugMapper;
    private final RedisTemplate<String,Object> redisTemplate;
    //创建处方
    public void createPrescription(Prescription prescription, List<PrescriptionDrug> drugs){
        prescription.setStatus("PENDING");
        prescriptionMapper.insert(prescription);
        for(PrescriptionDrug d:drugs){
            d.setPrescriptionId(prescription.getId());
            prescriptionDrugMapper.insert(d);
        }
        redisTemplate.opsForList().leftPush("prescription:pending",prescription.getId().toString());
        // 发 RabbitMQ 消息：异步通知药房有新处方
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.PRESCRIPTION_EXCHANGE,      // 交换机
                RabbitMQConfig.PRESCRIPTION_ROUTING_KEY,   // 路由键
                prescription.getId().toString()            // 消息内容（处方 ID）
        );

    }

    //listAll()
    public List<Prescription> listAll(){
        return prescriptionMapper.selectList(null);
    }

    //getbyid根据id查找处方还要他的药品明细
    public Map<String,Object> getById(Long id){

        Prescription prescription = prescriptionMapper.selectById(id);
        if(prescription == null){
            throw new BizException("处方不存在");
        }
        LambdaQueryWrapper<PrescriptionDrug> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrescriptionDrug::getPrescriptionId,id);
        List<PrescriptionDrug> drugs = prescriptionDrugMapper.selectList(wrapper);
        Map<String,Object> result = new HashMap<>();
        result.put("prescription", prescription);
        result.put("drugs", drugs);
        return result;
    }

    //从缓存队列中读取所有代发药处方id
    public List<Prescription> getPendingList(){
        List<Object> ids = redisTemplate.opsForList().range("prescription:pending", 0, -1);
        if(ids == null || ids.isEmpty()){
            return List.of();
        }
        List<Long> idList = ids.stream().map(o->Long.valueOf(o.toString())).toList();
        return prescriptionMapper.selectBatchIds(idList);
    }

}
