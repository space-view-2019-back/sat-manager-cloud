package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
public enum CustomizedParamHandleTypeEnum {
    FORMULA(1, "公式解析"),
    FUNCTION(2, "函数解析"),
    PROTOCOL(3, "协议解析");

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static CustomizedParamHandleTypeEnum getEnumByType(Integer type) {
        CustomizedParamHandleTypeEnum[] enums = CustomizedParamHandleTypeEnum.values();
        for (CustomizedParamHandleTypeEnum temp : enums) {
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
