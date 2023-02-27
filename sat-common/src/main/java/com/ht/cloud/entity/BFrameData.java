package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.vo.TelemetryParseConfig;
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
 * @since 2023-02-19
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
     * 原帧数据
     */
    private Integer frameCount;

    /**
     * 0-无区分 1-实时帧 2-延时帧
     */
    private Integer delayFlag;

    /**
     * 是否有效帧(false-无效 true-有效)
     */
    private Boolean validFlag;

    /**
     * 星上时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime satelliteTime;

    /**
     * 校准后星上时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime correctedSatelliteTime;

    /**
     * 入库时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime insertTime;

    /**
     * 测控/数传任务id
     * 对应b_telemetry_plan/b_data_transmission_task表id
     */
    private Long taskId;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * TD查询出数据封装的中转星时
     */
    @TableField(exist = false)
    private Timestamp satelliteTimestamp;

    @TableField(exist = false)
    private Long telemetryPlanId;

    /**
     * TD查询出数据的中转插入时间
     */
    @TableField(exist = false)
    private Timestamp insertTimestamp;


    public void setSatelliteTime(LocalDateTime satelliteTime) {
        this.satelliteTime = satelliteTime;
        this.satelliteTimestamp = Timestamp.valueOf(satelliteTime);
    }

    public void setInsertTime(LocalDateTime insertTime) {
        this.insertTime = insertTime;
        this.insertTimestamp = Timestamp.valueOf(insertTime);
    }

    /**
     * 将Timestamp转换为LocalDateTime
     */
    public void setSatelliteTimestamp(Timestamp satelliteTimestamp) {
        this.satelliteTimestamp = satelliteTimestamp;
        this.satelliteTime = DateUtil.toLocalDateTime(satelliteTimestamp);
    }

    /**
     * 将Timestamp转换为LocalDateTime
     */
    public void setInsertTimestamp(Timestamp insertTimestamp) {
        this.insertTimestamp = insertTimestamp;
        this.insertTime = DateUtil.toLocalDateTime(insertTimestamp);
    }
}
