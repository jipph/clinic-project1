package org.clinic.core.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.clinic.core.entity.AdmissionLog;
import org.clinic.core.mapper.AdmissionLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@RequiredArgsConstructor
@Service
public class AdmissionLogService {
    private final AdmissionLogMapper admissionLogMapper;

    //新增自动接诊
    public void createAdmission(AdmissionLog admissionLog,Long doctorId){
        admissionLog.setDoctorId(doctorId);
        admissionLog.setVisitTime(LocalDateTime.now());
        admissionLogMapper.insert(admissionLog);
    }

    //查患者历次接诊
    public List<AdmissionLog> listByPatient(Long patientId){
        LambdaQueryWrapper<AdmissionLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdmissionLog::getPatientId,patientId)
                .orderByDesc(AdmissionLog::getVisitTime);
        return admissionLogMapper.selectList(wrapper);
    }
}
