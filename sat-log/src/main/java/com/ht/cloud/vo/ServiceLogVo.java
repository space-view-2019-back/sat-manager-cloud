package com.ht.cloud.vo;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.SServiceLog;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
    
    /**
     * code，不同日志类型对应不同code
     */
    private String code;

    /**
     * 分页参数
     */
    private Page<SServiceLog> pageInfo;
}
