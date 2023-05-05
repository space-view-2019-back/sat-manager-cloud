package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.utils.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;


@Getter
@AllArgsConstructor
public enum QueryParamTypeEnum {

    /**
     * 全部类型
     */
    ALL (1),

    /**
     * 实时
     */
    LIVE (2),


    /**
     * 全部类型
     */
    DELAY (3),
    ;

    @JsonValue
    @EnumValue
    private Integer type;

    @JsonCreator
    public static QueryParamTypeEnum getEnum(Integer type) {
        for (QueryParamTypeEnum ety : QueryParamTypeEnum.values()) {
            if(ety.getType().equals(type)) {
                return ety;
            }
        }
        return null;
    }

}
