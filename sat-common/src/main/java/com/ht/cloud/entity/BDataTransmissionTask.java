package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-12-14
 */
@Data
@TableName(value = "b_data_transmission_task")
@EqualsAndHashCode(callSuper = false)
public class BDataTransmissionTask implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 数传任务代号
     */
    private String code;

    /**
     * 数传任务开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField("b_data_transmission_task.scheduled_start_time")
    private LocalDateTime scheduledStartTime;

    /**
     * 数传任务结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime scheduledEndTime;

    /**
     * 数传任务持续时间（分）
     */
    private String scheduledDuration;

    /**
     * 数据块
     */
    private String dataBlock;
    
    /**
     * 值班人员b_user_id表id
     */
    private Long caretakerUserId;

    /**
     * 上注时间
     */
    private LocalDateTime uploadTime;

    /**
     * 是否接收成功
     */
    private Integer receiveStatus;

    /**
     * 是否包含成像任务
     */
    private Boolean isContainImagingTask;

    /**
     * 数传任务备注
     */
    private String description;

    /**
     * b_satellite表id，卫星ID
     */
    @TableField("b_data_transmission_task.satellite_id")
    private Long satelliteId;

    /**
     * b_telemetry表id，计划上注圈次id
     */
    private Long scheduledPlanId;

    /**
     * b_telemetry表id，实际上注圈次id
     */
    private Long actualPlanId;

    /**
     * b_station表id，数传目标地面站id
     */
    @TableField("b_data_transmission_task.station_id")
    private Long stationId;
    
    /**
     * 状态 1 正常 2 取消  3禁用编辑
     */
    private Integer status = 1;
    
    /**
     * 地面站
     */
    private String Station;
    
    /**
     * 最高仰角
     */
    private String maxElevation;

    /**
     * 最低仰角
     */
    private String minElevation;
    

    /**
     * 数传任务接收图像数
     */
    private Integer receivePictureNumber;
    
    
    /**
     * 指令模板ID
     */
    private Long templateId;
    
    /**
     * 指令模板配置项
     */
    private String templateConfig;
    
    @TableField(exist = false)
    private BStation stationInfo;
    
    @TableField(exist = false)
    private Integer taskType= 2;
    
    /**
     * 数传模式：顺序回放/按地址回放/视频回放
     */
    private Integer mode;

    /**
     * 数传速率
     */
    private Double transmissionRate;
    
    /**
     * s_user表中userId对应的实体
     */
    @TableField(exist = false)
    private SUser caretakerUser;
    
    @TableField(exist = false)
    private BTelemetryPlan scheduledPlan;
    
    /**
     * b_satellite表中satelliteId对应的实体
     */
    @TableField(exist = false)
    private BSatellite satellite;
    
    
    /**
     * 供应商ID
     */
    @TableField(exist = false)
    private BProvider provider;
}
