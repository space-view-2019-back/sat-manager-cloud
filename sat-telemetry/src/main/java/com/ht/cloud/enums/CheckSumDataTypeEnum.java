package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CheckSumDataTypeEnum {
    DECRYPTED_DATA(0, "加扰前数据"),
    ENCRYPTED_DATA(1, "加扰后数据");

    private Integer type;
    private String description;

    public static CheckSumDataTypeEnum getEnumByType(Integer type) {
        CheckSumDataTypeEnum[] enums = CheckSumDataTypeEnum.values();
        for (CheckSumDataTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
        throw new RuntimeException("不存在该枚举项");
    }
}
