package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TaskTypeEnum {
    TELEMETRY_PLAN(1, "测控"),
    DATA_TRANSMISSION_TASK(2, "数传"),
    IMAGING_TASK(3, "成像"),
    REMOTE_SENSING_TASK(4, "遥感载荷"),
    METEOROLOGICAL_TASK(5, "气象载荷");

    private Integer type;
    private String desc;

    public static TaskTypeEnum getEnumByType(Integer type) {
        TaskTypeEnum[] enums = TaskTypeEnum.values();
        for (TaskTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
       	return null;
    }

}
