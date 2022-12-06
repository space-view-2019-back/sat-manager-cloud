package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum QueueStatusEnum {
    STOP(0, "中止"),
    SUSPEND(1, "暂停"),
    NORMAL(2, "正常"),
    UN_START(3, "未开始"),
    SKIP_INS(4, "跳过指令"),
    SKIP_GROUP_INS(5, "跳过分组指令");

    @EnumValue
    @JsonValue
    private Integer status;

    private String desc;

    @JsonCreator
    public static QueueStatusEnum getEnum(Integer status) {
        QueueStatusEnum[] enums = QueueStatusEnum.values();
        for (QueueStatusEnum temp : enums) {
            if (temp.getStatus().equals(status)) {
                return temp;
            }
        }
        return null;
    }
}