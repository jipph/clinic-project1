package org.clinic.common.constant;

import lombok.AllArgsConstructor;

@AllArgsConstructor
public enum GenderEnum {
    FEMALE(1,"女"),
    MALE(0,"男");
    private final int code;
    private final String desc;
}
