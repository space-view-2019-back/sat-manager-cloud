package com.ht.cloud.entity;

import java.time.LocalDateTime;

import org.apache.commons.lang3.time.DateUtils;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.fasterxml.jackson.annotation.JsonFormat;


import java.io.Serializable;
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
public class SServiceLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 微服务名称
     */
    private String service ;

    /**
     * 日志类型
     */
    private Integer type;

    /**
     * 日志类型关联ID
     */
    private Long typeInfo;

    /**
     * 日志内容
     */
    private String content;
    
    
    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 插入时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime insertTime;


}
