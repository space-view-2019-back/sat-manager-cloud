package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TaskInsTypeEnum {
    CUSTOM(1, "自定义数据块"),
    INS_FORMAT(2, "指令数据块"),
    TEMPLATE_FORMAT(3, "模板数据块");

    private Integer type;
    private String desc;

    public static TaskInsTypeEnum getEnum(Integer type) {
        TaskInsTypeEnum[] enums = TaskInsTypeEnum.values();
        for (TaskInsTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
       	return null;
    }

}
