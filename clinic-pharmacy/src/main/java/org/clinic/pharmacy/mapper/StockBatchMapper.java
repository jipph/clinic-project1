package org.clinic.pharmacy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.clinic.pharmacy.entity.StockBatch;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface StockBatchMapper extends BaseMapper<StockBatch> {
}
