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
 * @since 2023-02-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BPackageData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 遥测包数据
     */
    private String packageData;

    /**
     * 延遥标识
     * true-延时
     * false-实时
     */
    private Boolean delayFlag;

    /**
     * 正确性标识
     * true-正确包
     * false-错误包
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
     * b_package表id
     */
    private Long packageId;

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
     * 入库数据源，数据默认入TD
     */
    @TableField(exist = false)
    private SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;

    /**
     * 数据对应的遥测包
     */
    @TableField(exist = false)
    private BPackage bPackage;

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
