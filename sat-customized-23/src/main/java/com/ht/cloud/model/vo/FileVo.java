package com.ht.cloud.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

 @Data
 @EqualsAndHashCode(callSuper = false)
@AllArgsConstructor
@NoArgsConstructor
 public class FileVo {
    
    private String fileName;
    
    private Long updateTime = 0L;

    public FileVo(String fileName) {
        super();
        this.fileName = fileName;
    }
    
}
