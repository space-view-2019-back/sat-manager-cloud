package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public enum DelayFlagEnum {
    NORMAL(1),
    REALTIME(2),
    DELAYED(3);

    @Setter
    @EnumValue
    private Integer type;

    @JsonCreator
    public static DelayFlagEnum getEnumByType(Integer type) {
        DelayFlagEnum[] enums = DelayFlagEnum.values();
        for (DelayFlagEnum temp : enums) {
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

    public Boolean isDelayed() {
        if (this == NORMAL) {
            return null;
        }
        return this == DELAYED;
    }

    public static DelayFlagEnum getEnum(Boolean delayed) {
        if (delayed) {
            return DELAYED;
        } else {
            return REALTIME;
        }
    }
}
