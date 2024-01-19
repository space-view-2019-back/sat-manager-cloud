package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionQueueStatusEnum {
    STOP(0, "中止"),
    SUSPEND(1, "暂停"),
    NORMAL(2, "正常"),
    UN_START(3, "未开始"),
    SKIP_INS(4, "跳过指令"),
    SKIP_GROUP_INS(5, "跳过分组指令");

    private Integer status;

    private String desc;

    public static InstructionQueueStatusEnum getEnum(Integer status) {
        InstructionQueueStatusEnum[] enums = InstructionQueueStatusEnum.values();
        for (InstructionQueueStatusEnum temp : enums) {
            if (temp.getStatus().equals(status)) {
                return temp;
            }
        }
        return null;
    }
}