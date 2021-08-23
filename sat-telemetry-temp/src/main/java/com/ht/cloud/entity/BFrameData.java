package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BFrameData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 原帧数据
     */
    private String frameData;

    /**
     * 0-无区分 1-实时帧 2-延时帧
     */
    private Integer delayFlag;

    /**
     * 星上时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime satelliteTime;

    /**
     * 入库时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime insertTime;

    /**
     * b_satellite表id
     */
    private Long satelliteId;
    
    
    private Long stationId;

    /**
     * 是否有效帧(false-无效 true-有效)
     */
    private Boolean isValid;

    /**
     * 遥测圈次id，对应b_telemetry_plan表id
     */
    private Long telemetryPlanId;
    
    
    @TableField(exist = false)
    private Timestamp satelliteTimeTamp;

    /**
     * 入库时间
     */
    @TableField(exist = false)
    private Timestamp insertTimeTamp;
}
