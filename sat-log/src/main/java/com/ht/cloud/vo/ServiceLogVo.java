package com.ht.cloud.vo;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class ServiceLogVo implements Serializable {

    private static final long serialVersionUID = 1L;


    /**
     * 日志类型
     */
    private Integer type;
    
    /**
     * 开始时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;
    
    /**
     * code，不同日志类型对应不同code
     */
    private String code;

}
