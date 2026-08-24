package org.clinic.common.constant;

import lombok.Getter;

@Getter
public enum PayStatusEnum {
    PAID("PAID", "已支付"),
    REFUNDED("REFUNDED", "已退费");

    private final String code;
    private final String desc;

    PayStatusEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
