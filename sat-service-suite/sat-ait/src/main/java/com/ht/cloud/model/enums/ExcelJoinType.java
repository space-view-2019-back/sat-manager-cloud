package com.ht.cloud.model.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.utils.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;


@Getter
@AllArgsConstructor
public enum ExcelJoinType {

    /**
     * 空类型，直接取值
     */
    EMPTY ("EMPTY",StrUtil.EMPTY),

    /**
     * 横向用括号拼接
     */
    ROW_BRACKETS_JOIN ("ROW_BRACKETS_JOIN","%s(%s)"),
    /**
     * 纵向用换行拼接
     */
    COLUMN_CR_JOIN("COLUMN_CR_JOIN",StrUtil.CR),
    ;

    @JsonValue
    @EnumValue
    private String type;

    private String joinFmt;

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
