package org.clinic.core.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.clinic.common.exception.BizException;
import org.clinic.core.entity.Dossier;
import org.clinic.core.mapper.DossierMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DossierService {

    private final DossierMapper dossierMapper;

    // 根据接诊ID查病历
    public Dossier getByAdmissionId(Long admissionId) {
        LambdaQueryWrapper<Dossier> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Dossier::getAdmissionId, admissionId)
               .last("LIMIT 1");   // 限制只查一条，避免同一接诊重复病历时报错
        Dossier dossier = dossierMapper.selectOne(wrapper);
        if (dossier == null) {
            throw new BizException("该接诊暂无病历");
        }
        return dossier;
    }

    // 查患者历史病历
    public List<Dossier> listByPatient(Long patientId) {
        LambdaQueryWrapper<Dossier> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Dossier::getPatientId, patientId)
               .orderByDesc(Dossier::getCreatedAt);
        return dossierMapper.selectList(wrapper);
    }

    // 创建病历（有则更新，无则创建，防止一个接诊多条病历）
    public void saveDossier(Dossier dossier) {
        if (dossier.getAdmissionId() == null) {
            throw new BizException("接诊ID不能为空");
        }
        // 检查该接诊是否已有病历
        LambdaQueryWrapper<Dossier> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Dossier::getAdmissionId, dossier.getAdmissionId())
               .last("LIMIT 1");
        Dossier exist = dossierMapper.selectOne(wrapper);
        if (exist != null) {
            // 已有病历 → 更新
            dossier.setId(exist.getId());
            dossierMapper.updateById(dossier);
        } else {
            // 没有 → 创建
            dossierMapper.insert(dossier);
        }
    }

    // 更新病历
    public void updateDossier(Dossier dossier) {
        Dossier exist = dossierMapper.selectById(dossier.getId());
        if (exist == null) {
            throw new BizException("病历不存在");
        }
        dossierMapper.updateById(dossier);
    }

    // 逻辑删除
    public void deleteDossier(Long id) {
        Dossier exist = dossierMapper.selectById(id);
        if (exist == null) {
            throw new BizException("病历不存在");
        }
        dossierMapper.deleteById(id);
    }
}
