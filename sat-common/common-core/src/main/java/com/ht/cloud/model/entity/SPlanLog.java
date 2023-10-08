package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-01-05
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SPlanLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 日志所属分系统类型
     */
    private String systemType;

    /**
     * 日志内容
     */
    private String content;

    /**
     * 插入时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime insertTime;

    /**
     * 任务id，对应b_telemetry_plan、b_data_transmission_task等表id
     */
    private Long planId;

    /**
     * 任务类型 1-遥测任务 2-数传任务 3-成像任务
     */
    private Integer planType;
}
