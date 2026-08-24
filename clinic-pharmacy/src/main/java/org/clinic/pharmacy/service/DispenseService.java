package org.clinic.pharmacy.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.clinic.auth.entity.User;
import org.clinic.auth.mapper.UserMapper;
import org.clinic.common.constant.FrequencyEnum;
import org.clinic.common.exception.BizException;
import org.clinic.core.entity.AdmissionLog;
import org.clinic.core.entity.Patient;
import org.clinic.core.entity.Prescription;
import org.clinic.core.entity.PrescriptionDrug;
import org.clinic.core.mapper.AdmissionLogMapper;
import org.clinic.core.mapper.PatientMapper;
import org.clinic.core.mapper.PrescriptionDrugMapper;
import org.clinic.core.mapper.PrescriptionMapper;
import org.clinic.pharmacy.dto.PendingPrescriptionVO;
import org.clinic.pharmacy.entity.Drug;
import org.clinic.pharmacy.entity.StockBatch;
import org.clinic.pharmacy.mapper.DrugMapper;
import org.clinic.pharmacy.mapper.StockBatchMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
@Service
public class DispenseService {
    private final PrescriptionMapper prescriptionMapper;
    private final PrescriptionDrugMapper prescriptionDrugMapper;
    private final StockBatchMapper stockBatchMapper;
    private final UserMapper userMapper;
    private final PatientMapper patientMapper;
    private final AdmissionLogMapper admissionLogMapper;
    private final DrugMapper drugMapper;
    private final RedisTemplate<String,Object> redisTemplate;

    @Transactional
    public void confirmDispense(Long prescriptionId){
        Prescription prescription =  prescriptionMapper.selectById(prescriptionId);
        if(prescription == null){
            throw new BizException("处方不存在");
        }

        // 先扣库存（容易失败，放最前，失败则事务回滚）
        LambdaQueryWrapper<PrescriptionDrug> w = new LambdaQueryWrapper<>();
        w.eq(PrescriptionDrug::getPrescriptionId,prescriptionId);
        List<PrescriptionDrug>  drugs = prescriptionDrugMapper.selectList(w);
        for(PrescriptionDrug d : drugs){

            int times = FrequencyEnum.getTimesPerDay(d.getFrequency());
            int quantity =  times * d.getDays();   // long 计算，避免 int 溢出
            if (quantity > Integer.MAX_VALUE) {
                throw new BizException("药品数量过大，请检查");
            }
            deductStock(d.getDrugId(), (int) quantity);
        }

        // 库存都扣成功了，改处方状态
        prescription.setStatus("DISPENSED");
        prescriptionMapper.updateById(prescription);

        // 最后移出 Redis 队列
        redisTemplate.opsForList().remove("prescription:pending",0,prescriptionId.toString());
    }

    public void deductStock(Long drugId,int quantity){
        // 校验：数量必须为正，防止负数绕过"库存不足"检查
        if(quantity <= 0){
            throw new BizException("扣减数量非法");
        }
        LambdaQueryWrapper<StockBatch> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StockBatch::getDrugId,drugId)
                .orderByAsc(StockBatch::getExpireDate);
        List<StockBatch> batches = stockBatchMapper.selectList(wrapper);
        int remain = quantity;
        for(StockBatch batch:batches){
            if(remain <= 0){
                break;
            }
            int stock = batch.getQuantity();
            if(stock<=0) continue;
            int deduct = Math.min(stock,remain);
            batch.setQuantity(stock-deduct);
            stockBatchMapper.updateById(batch);   // 必须加这行！
            if(batch.getQuantity() == 0){
                redisTemplate.opsForZSet().remove("stock:expiring",batch.getId().toString());
            }
            remain -= deduct;
        }
        if (remain > 0) {
            throw new BizException("库存不足，无法发药");
        }

    }

    // 查待发药处方（联查医生姓名、患者姓名、药品明细）
    public List<PendingPrescriptionVO> getPendingList() {
        List<Object> ids = redisTemplate.opsForList().range("prescription:pending", 0, -1);
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> idList = ids.stream().map(o -> Long.valueOf(o.toString())).toList();
        List<Prescription> prescriptions = prescriptionMapper.selectBatchIds(idList);

        List<PendingPrescriptionVO> result = new ArrayList<>();
        for (Prescription p : prescriptions) {
            PendingPrescriptionVO vo = new PendingPrescriptionVO();
            vo.setPrescriptionId(p.getId());

            // 医生姓名
            User doctor = userMapper.selectById(p.getDoctorId());
            vo.setDoctorName(doctor != null ? doctor.getName() : "未知");

            // 患者姓名：处方 -> 接诊 -> 患者
            AdmissionLog admission = admissionLogMapper.selectById(p.getAdmissionId());
            if (admission != null) {
                Patient patient = patientMapper.selectById(admission.getPatientId());
                vo.setPatientName(patient != null ? patient.getName() : "未知");
            } else {
                vo.setPatientName("未知");
            }

            // 药品明细
            LambdaQueryWrapper<PrescriptionDrug> w = new LambdaQueryWrapper<>();
            w.eq(PrescriptionDrug::getPrescriptionId, p.getId());
            List<PrescriptionDrug> drugs = prescriptionDrugMapper.selectList(w);
            List<PendingPrescriptionVO.DrugItemVO> items = new ArrayList<>();
            for (PrescriptionDrug d : drugs) {
                PendingPrescriptionVO.DrugItemVO item = new PendingPrescriptionVO.DrugItemVO();
                Drug drug = drugMapper.selectById(d.getDrugId());
                item.setDrugName(drug != null ? drug.getName() : "未知");
                item.setDosage(d.getDosage());
                item.setFrequency(d.getFrequency());
                item.setDays(d.getDays());
                items.add(item);
            }
            vo.setDrugs(items);
            result.add(vo);
        }
        return result;
    }

}
