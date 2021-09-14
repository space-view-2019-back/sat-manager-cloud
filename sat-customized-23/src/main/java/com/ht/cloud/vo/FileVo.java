 package com.ht.cloud.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
 @EqualsAndHashCode(callSuper = false)
 public class FileVo {
    
    private String fileName;
    
    private Long updateTime = 0L;

    public FileVo(String fileName) {
        super();
        this.fileName = fileName;
    }
    
}
