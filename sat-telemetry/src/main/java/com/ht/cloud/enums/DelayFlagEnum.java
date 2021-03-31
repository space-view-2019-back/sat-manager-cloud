package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum DelayFlagEnum {
    NO_DELAY_FLAG(0),
    NOT_DELAY(1),
    IS_DELAY(2);

    private Integer type;

}
