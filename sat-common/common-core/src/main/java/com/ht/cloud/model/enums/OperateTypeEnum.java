package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum OperateTypeEnum {

    ADD(1, "添加"),
    UPDATE(2, "修改"),
    DELETE(3, "删除"),
    DISABLE(4, "禁用"),
    ENABLE(5, "启用");


    @EnumValue
    @JsonValue
    private Integer type;

    private String desc;

    @JsonCreator
    public static OperateTypeEnum getEnum(Integer type) {
        OperateTypeEnum[] enums = OperateTypeEnum.values();
        for (OperateTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }
}
