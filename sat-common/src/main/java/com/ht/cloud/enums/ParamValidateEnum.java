package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ParamValidateEnum {
    THRESHOLD_ERROR((short) 1, "阈值错误"),
    NORMAL_STATUS_ERROR((short) 2, "不为正常状态错误"),
    ABNORMAL_STATUS_ERROR((short) 3, "不为异常状态错误"),
    UNCHANGED_ERROR((short) 4, "时间不变错误"),
    DECREASE_ERROR((short) 5, "时间递减错误"),
    INCREASE_ERROR((short) 6, "时间递增错误"),
    ALGORITHMIC_ERROR((short) 7, "计算错误"),
    MODULAR_ADDITION_ERROR((short) 8, "模加错误");

    private final Short value;
    private final String desc;
}
