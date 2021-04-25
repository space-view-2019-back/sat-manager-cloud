package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PlanTypeEnum {
    TELEMETRY_PLAN(1, "遥测任务"),
    DATA_TRANSMISSION_TASK(2, "数传任务"),
    IMAGING_TASK(3, "成像任务"),
    REMOTE_SENSING_TASK(4, "遥感载荷任务"),
    METEOROLOGICAL_TASK(5, "气象载荷任务");

    private Integer type;
    private String description;

    public static PlanTypeEnum getEnumByType(Integer type) {
        PlanTypeEnum[] enums = PlanTypeEnum.values();
        for (PlanTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
       	return null;
    }

    public static PlanTypeEnum getEnumByDescription(String description) {
        PlanTypeEnum[] enums = PlanTypeEnum.values();
        for (PlanTypeEnum temp : enums) {
            if (temp.description.equals(description)) {
                return temp;
            }
        }
        throw new RuntimeException("不存在该枚举项");
    }
}
