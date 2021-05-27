package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InsJudgeTypeEnum {
    
    AUTO(1,"自动判断"),
    MANUAL(2,"人工判断");
    
    private Integer insertType;
    
    private String desc;
    
    public static InsJudgeTypeEnum getEnum(Integer insertType) {
        InsJudgeTypeEnum[] enums = InsJudgeTypeEnum.values();
        for (InsJudgeTypeEnum temp : enums) {
            if (temp.getInsertType().equals(insertType)) {
                return temp;
            }
        }
       return null;
    }
}
