package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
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
    private LocalDateTime startTime;

    /**
     * 数传任务结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime endTime;

    /**
     * 数传任务持续时间（分）
     */
    private Double duration;

    /**
     * 数传模式：顺序回放/按地址回放/视频回放
     */
    private Integer mode;

    /**
     * 数传速率
     */
    private Double transmissionRate;

    /**
     * 数据块
     */
    private String dataBlock;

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
    private Integer satelliteId;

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
    private Long targetStationId;

    /**
     * 数传任务接收图像数
     */
    private Integer receivePictureNumber;
    /*========================以下为自定义参数========================*/
    /**
     * b_satellite表中satelliteId对应的实体
     */
    @TableField(exist = false)
    private BSatellite satellite;

    /**
     * b_telemetry表中telemetryId对应的实体
     */
    @TableField(exist = false)
    private BTelemetryPlan scheduledPlan;

    /**
     * b_telemetry表中telemetryId对应的实体
     */
    @TableField(exist = false)
    private BTelemetryPlan actualPlan;

    /**
     * b_station表中stationId对应的实体
     */
    @TableField(exist = false)
    private BStation targetStation;

    /**
     * 目标地面站的名称
     */
    @TableField(exist = false)
    private String targetStationName;

    /**
     * 数传模式名称
     */
    @TableField(exist = false)
    private String modeDescription;

    @TableField(exist = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    LocalDateTime[] timeRange;
}
