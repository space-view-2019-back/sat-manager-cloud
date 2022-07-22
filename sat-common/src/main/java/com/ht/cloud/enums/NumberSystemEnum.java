package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

/**
 * 进制类型
 */
@AllArgsConstructor
public enum NumberSystemEnum {
    BIN(1, "二进制"),
    OCT(2, "八进制"),
    DEC(3, "十进制"),
    HEX(4, "十六进制");

    @Setter
    @EnumValue
    private Integer type;

    @Getter
    @Setter
    private String desc;

    @JsonCreator
    public static NumberSystemEnum getEnumByType(Integer type) {
        NumberSystemEnum[] enums = NumberSystemEnum.values();
        for (NumberSystemEnum temp : enums) {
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
