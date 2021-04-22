package com.ht.cloud.entity;

import java.time.LocalDateTime;
import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BTelemetryPlan implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 圈次代码
     */
    private String code;

    /**
     * 站点
     */
    private String station;

    /**
     * 计划开始时间
     */
    private LocalDateTime scheduledStartTime;

    /**
     * 计划结束时间
     */
    private LocalDateTime scheduledEndTime;

    /**
     * 实际开始时间
     */
    private LocalDateTime actualStartTime;

    /**
     * 实际结束时间
     */
    private LocalDateTime actualEndTime;

    /**
     * 最高仰角
     */
    private String maxElevation;

    /**
     * 最低仰角
     */
    private String minElevation;

    /**
     * 预计过境时长
     */
    private String scheduledDuration;

    /**
     * 值班人员b_user_id表id
     */
    private Long caretakerUserId;

    /**
     * 数据更新时间
     */
    private LocalDateTime updateTime;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * 是否是系统自动添加的圈次
     */
    private Boolean isAutoAdd;

    /**
     * 圈次描述
     */
    private String description;

    /**
     * 圈次标记，默认1 此数据可以修改，0 不可修改
     */
    private Integer flag;


}
