package org.clinic.pharmacy.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.clinic.pharmacy.entity.PayRecord;
import org.springframework.stereotype.Repository;

@Mapper
@Repository
public interface PayRecordMapper extends BaseMapper<PayRecord>{
    @Select("SELECT COALESCE(SUM(amount), 0) FROM pay_record WHERE status = 'PAID' AND DATE(created_at) = #{date}")
    java.math.BigDecimal sumRevenueByDate(@Param("date") String date);

}
