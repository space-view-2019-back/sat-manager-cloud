package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RawValueTypeEnum {
    FLOAT(65),              // 浮点
    DOUBLE(66),             // 双精度
    UNSIGNED_INTEGER(68),   // 无符号整形
    SIGNED_INTEGER(73);     // 有符号整形

    private Integer type;

    public static RawValueTypeEnum getEnumByType(Integer type) {
        RawValueTypeEnum[] enums = RawValueTypeEnum.values();
        for (RawValueTypeEnum temp : enums) {
            if (temp.type.equals(type)) {
                return temp;
            }
        }
        throw new RuntimeException("不存在该枚举项");
    }
}
