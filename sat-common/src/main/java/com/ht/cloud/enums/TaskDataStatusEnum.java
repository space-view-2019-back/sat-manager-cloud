package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
public enum TaskDataStatusEnum {
    WAITING(0, "未处理"),
    DOWNLOADING(1, "下载中"),
    HANDLING(2, "处理中"),
    HANDLE_SUCCESS(3, "处理成功"),
    HANDLE_FAIL(3, "处理失败");

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static TaskDataStatusEnum getEnumByType(Integer type) {
        TaskDataStatusEnum[] enums = TaskDataStatusEnum.values();
        for (TaskDataStatusEnum temp : enums) {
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
