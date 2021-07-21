 package com.ht.cloud.vo.hy;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class RespEmergencyApplyDetailVo {
    
    /**
     *  全局唯一标识
     */
    private String uuid;

    /**
     * 测控设备UAC对应十进制
     */
    private Integer device;
    
    /**
     * 弧段开始时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime start;
    
    /**
     * 弧段结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime end;
   
}
