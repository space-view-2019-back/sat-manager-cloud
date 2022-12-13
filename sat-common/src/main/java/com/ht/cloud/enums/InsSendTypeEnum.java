package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public enum InsSendTypeEnum {

    AUTO(1, "需要前后判"),
    UN_SEND(3, "仅记录"),
    MANUAL_SEND(4, "不需要前后判"),
    BLIND_SEND(5, "直接发送"),
    UPLOAD_SEND(6, "软件上注");

    @Setter
    @EnumValue
    private Integer type;

    private String desc;

    @JsonCreator
    public static InsSendTypeEnum getEnum(Integer type) {
        InsSendTypeEnum[] enums = InsSendTypeEnum.values();
        for (InsSendTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }
}
