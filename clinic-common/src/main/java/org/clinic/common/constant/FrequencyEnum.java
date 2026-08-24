package org.clinic.common.constant;

import lombok.Getter;

@Getter
public enum FrequencyEnum {
    QD("qd", 1),    // 每天1次
    BID("bid", 2),  // 每天2次
    TID("tid", 3),  // 每天3次
    QID("qid", 4),  // 每天4次
    PRN("prn", 1);  // 按需，简化为1

    private final String code;
    private final int timesPerDay;

    FrequencyEnum(String code, int timesPerDay) {
        this.code = code;
        this.timesPerDay = timesPerDay;
    }

    // 根据 code 找对应枚举，找不到默认 1
    public static int getTimesPerDay(String code) {
        for (FrequencyEnum f : values()) {
            if (f.code.equalsIgnoreCase(code)) {
                return f.timesPerDay;
            }
        }
        return 1;
    }
}
