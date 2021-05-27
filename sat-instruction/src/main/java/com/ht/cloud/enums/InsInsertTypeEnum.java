package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InsInsertTypeEnum {
    
    FIRST_NODE(1,"节点头部插入"),
    LAST_NODE(2,"节点尾部插入");
    
    private Integer insertType;
    
    private String desc;
    
    public static InsInsertTypeEnum getEnum(Integer insertType) {
        InsInsertTypeEnum[] enums = InsInsertTypeEnum.values();
        for (InsInsertTypeEnum temp : enums) {
            if (temp.getInsertType().equals(insertType)) {
                return temp;
            }
        }
       return null;
    }
}
