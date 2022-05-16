 package com.ht.cloud.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
 @NoArgsConstructor
 @AllArgsConstructor
 
 public class TaskDataMainVo {

    private String handleConfig;
    
    private String operateUser;
    
    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    
    private List<TaskDataDtlVo> childrenData;

    public TaskDataMainVo(String handleConfig, String operateUser) {
        super();
        this.handleConfig = handleConfig;
        this.operateUser = operateUser;
    }
    
}
