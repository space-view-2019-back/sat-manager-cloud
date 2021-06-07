package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InsSendTypeEnum {
    
    AUTO(1,"自动发送"),
    WAIT_INS(2,"听口令发送"),
    UN_SEND(3,"只看不发送"),
    MANUAL_SEND(4,"手动发送");
    
    private Integer insertType;
    
    private String desc;
    
    public static InsSendTypeEnum getEnum(Integer insertType) {
        InsSendTypeEnum[] enums = InsSendTypeEnum.values();
        for (InsSendTypeEnum temp : enums) {
            if (temp.getInsertType().equals(insertType)) {
                return temp;
            }
        }
       return null;
    }
}
