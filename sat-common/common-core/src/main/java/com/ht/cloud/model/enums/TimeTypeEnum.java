package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public enum TimeTypeEnum {
    SATELLITE_TIME(1),
    INSERT_TIME(2);

    @Setter
    @EnumValue
    private Integer type;

    @JsonCreator
    public static TimeTypeEnum getEnumByType(Integer type) {
        TimeTypeEnum[] enums = TimeTypeEnum.values();
        for (TimeTypeEnum temp : enums) {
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



