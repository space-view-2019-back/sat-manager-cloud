package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.utils.DateUtil;
import lombok.*;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-26
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParamData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 源码值
     */
    private String rawValue;

    /**
     * 工程值
     */
    private Double paramValue;

    /**
     * 工程值（描述类型-带详情 非描述类型-带符号）
     */
    private String paramValueDetail;

    /**
     * 实时/延时标志 false-实时 true-延时
     */
    private Boolean delayFlag;

    /**
     * 异常标识 1-超出门限错误 2-状态类错误 3-随时间变化错误 4-关联判读错误
     */
    private Short errorFlag;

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
     * b_param表id
     */
    private Long paramId;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * b_telemetry_plan表id
     */
    private Long telemetryPlanId;

    /**
     * 是否需要进行星时校准
     */
    @TableField(exist = false)
    private Boolean needCorrectTime = true;

    /**
     * 是否需要健康判读
     */
    @TableField(exist = false)
    private Boolean needHealthCheck = true;

    /**
     * 是否需要WebSocket推送
     */
    @TableField(exist = false)
    private Boolean needPushByWebSocket = true;

    /**
     * 入库数据源，数据默认入TD
     */
    @TableField(exist = false)
    private SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;

    /**
     * 数据对应的遥测参数
     */
    @TableField(exist = false)
    private BParam param;

    /**
     * 数据对应的遥测帧的插入时间
     */
    @TableField(exist = false)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime frameDataInsertTime;

    /**
     * 参数名
     */
    @TableField(exist = false)
    private String paraName;

    /**
     * 参数代号
     */
    @TableField(exist = false)
    private String paraCode;

    /**
     * 逻辑删除标志
     */
    @TableField(exist = false)
    private Boolean deleteFlag;

    /**
     * TD查询出数据封装的中转星时
     */
    @TableField(exist = false)
    private Timestamp satelliteTimestamp;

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

    @AllArgsConstructor
    public enum SaveDataSource {
        NONE(1, "不入库"),
        TD_ENGINE(2, "TD数据库"),
        POSTGRE_SQL(3, "PG数据库");

        @Setter
        @EnumValue
        private Integer type;

        @Getter
        @Setter
        private String desc;

        @JsonCreator
        public static SaveDataSource getEnumByType(Integer type) {
            SaveDataSource[] enums = SaveDataSource.values();
            for (SaveDataSource temp : enums) {
                if (temp.type.equals(type)) {
                    return temp;
                }
            }
            return null;
        }

        @JsonValue
        public Integer getType() {
            return type;
        }
    }
}
