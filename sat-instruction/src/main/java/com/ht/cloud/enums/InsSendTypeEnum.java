package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InsSendTypeEnum {

    AUTO(1, "需要前后判"),
    UN_SEND(3, "仅记录"),
    MANUAL_SEND(4, "不需要前后判"),
    BLIND_SEND(5, "直接发送"),
    UPLOAD_SEND(6, "软件上注");

    private Integer insertType;

    private String desc;

    public static InsSendTypeEnum getEnum(Integer insertType) {
        InsSendTypeEnum[] enums = InsSendTypeEnum.values();
        for (InsSendTypeEnum temp : enums) {
            if (temp.getInsertType().equals(insertType)) {
                return temp;
            }
        }
        return null;
    }
}
