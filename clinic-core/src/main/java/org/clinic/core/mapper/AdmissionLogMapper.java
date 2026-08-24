package org.clinic.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.clinic.core.entity.AdmissionLog;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface AdmissionLogMapper extends BaseMapper<AdmissionLog> {
    @Select("SELECT COUNT(*) from admission_log where date(visit_time) = #{date}")
    Integer countByDate(@Param("date") String date);
}
