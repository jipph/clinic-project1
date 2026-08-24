package org.clinic.pharmacy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.clinic.pharmacy.entity.Drug;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface DrugMapper extends BaseMapper<Drug> {
}
