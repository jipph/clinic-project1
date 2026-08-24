package org.clinic.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.clinic.core.entity.Patient;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface PatientMapper extends BaseMapper<Patient> {
}
