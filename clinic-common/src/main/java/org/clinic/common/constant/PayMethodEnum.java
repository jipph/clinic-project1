package org.clinic.common.constant;

import lombok.Getter;

@Getter
public enum PayMethodEnum {
    CASH("CASH", "现金"),
    WECHAT("WECHAT", "微信"),
    ALIPAY("ALIPAY", "支付宝");

    private final String code;
    private final String desc;

    PayMethodEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
