package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
public enum TaskDataTypeEnum {
    TELEMETRY_FRAME_FILE(1, "遥测帧DAT文件"),
    DATA_TRANSMISSION_TASK_FILE(2, "数传文件DAT"),
    IMAGING_TASK_FILE(3, "成像任务数据"),
    AIS_FILE(4, "AIS文件数据");

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static TaskDataTypeEnum getEnumByType(Integer type) {
        TaskDataTypeEnum[] enums = TaskDataTypeEnum.values();
        for (TaskDataTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
        return null;
    }

    @JsonValue
    public Integer getType() {
        return type;
    }
}
