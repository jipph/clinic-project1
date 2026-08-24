package org.clinic.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.clinic.core.entity.PrescriptionDrug;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface PrescriptionDrugMapper extends BaseMapper<PrescriptionDrug> {
}
