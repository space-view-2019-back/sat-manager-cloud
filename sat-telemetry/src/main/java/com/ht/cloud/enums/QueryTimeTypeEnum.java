package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;


@Getter
@AllArgsConstructor
public enum QueryTimeTypeEnum {

    /**
     * 星时
     */
    SATELLITE (1),

    /**
     * 插入时间
     */
    INSERT (2),

    ;

    @JsonValue
    @EnumValue
    private Integer type;

    @JsonCreator
    public static QueryTimeTypeEnum getEnum(Integer type) {
        for (QueryTimeTypeEnum ety : QueryTimeTypeEnum.values()) {
            if(ety.getType().equals(type)) {
                return ety;
            }
        }
        return null;
    }

}
