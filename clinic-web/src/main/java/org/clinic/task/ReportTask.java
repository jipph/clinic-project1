package org.clinic.task;

import org.clinic.core.mapper.AdmissionLogMapper;
import org.clinic.entity.ReportDaily;
import org.clinic.mapper.ReportDailyMapper;
import org.clinic.pharmacy.mapper.PayRecordMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class ReportTask {
    @Autowired
    private PayRecordMapper payRecordMapper;

    @Autowired
    private AdmissionLogMapper admissionLogMapper;

    @Autowired
    private ReportDailyMapper reportDailyMapper;

    @Scheduled(cron = "*/10 * * * * ?")
    public void generateDailyReport(){
        String yesterday = LocalDate.now().minusDays(1).toString();
        BigDecimal revenue = payRecordMapper.sumRevenueByDate(yesterday);
        Integer admissions = admissionLogMapper.countByDate(yesterday);

        ReportDaily report = new ReportDaily();
        report.setReportDate(LocalDate.now().minusDays(1));
        report.setTotalRevenue(revenue);
        report.setAdmissionCount(admissions);
        reportDailyMapper.insert(report);

        System.out.println("📊 统计完成：" + yesterday + " 营收=" + revenue + " 接诊=" + admissions);
    }

}
