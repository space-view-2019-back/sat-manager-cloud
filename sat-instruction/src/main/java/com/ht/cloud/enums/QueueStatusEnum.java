 package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
 @AllArgsConstructor
 public enum QueueStatusEnum {
     
     STOP(0,"中止"),
     SUSPEND(1,"暂停"),
     NORMAL(2,"正常"),
     UN_TRANSIT(3,"未过境");
     
     private Integer status;
     
     private String desc;
     
     public static QueueStatusEnum getEnum(Integer status) {
         QueueStatusEnum[] enums = QueueStatusEnum.values();
         for (QueueStatusEnum temp : enums) {
             if (temp.getStatus().equals(status)) {
                 return temp;
             }
         }
        return null;
     }
 }