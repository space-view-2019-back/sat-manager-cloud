package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
public enum UserPermissionModifyTypeEnum {

    ADD(1, "添加"),
    REMOVE(2, "删除"),
    REPLACE(3, "替换");

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static UserPermissionModifyTypeEnum getEnum(Integer type) {
        UserPermissionModifyTypeEnum[] enums = UserPermissionModifyTypeEnum.values();
        for (UserPermissionModifyTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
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
