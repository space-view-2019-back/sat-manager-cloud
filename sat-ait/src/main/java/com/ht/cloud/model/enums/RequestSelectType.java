package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.utils.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;


@Getter
@AllArgsConstructor
public enum RequestSelectType {

    BT ("BT"),
    SAT ("SAT"),
    ST ("ST"),
    PKG ("PKG"),
    PAR ("PAR"),
    CMD ("CMD"),;

    @JsonValue
    @EnumValue
    private String type;

    @JsonCreator
    public static RequestSelectType getEnum(String type) {
        if(StrUtil.isEmpty(type)){
            return null;
        }
        for (RequestSelectType ety : RequestSelectType.values()) {
            if(ety.getType().equals(type.substring(0,ety.getType().length()))) {
                return ety;
            }
        }
        return null;
    }

}
