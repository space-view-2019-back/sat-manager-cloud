package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
public enum UserPermissionTypeEnum {

    RESOURCE(1, "资源"),
    SATELLITE(2, "卫星"),
    PARAM(3, "参数"),
    CUSTOMIZED_PARAM(4, "自定义参数"),
    PACKAGE(5, "遥测包"),
    CUSTOMIZED_PACKAGE(6, "自定义遥测包"),
    ;

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static UserPermissionTypeEnum getEnum(Integer type) {
        UserPermissionTypeEnum[] enums = UserPermissionTypeEnum.values();
        for (UserPermissionTypeEnum temp : enums) {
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
