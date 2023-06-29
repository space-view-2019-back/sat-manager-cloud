package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.utils.DateUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2023-02-19
 */
@Data
@NoArgsConstructor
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

    /**
     * 包下面解析出来的数据
     */
    @TableField(exist = false)
    private List<BParamData> paramDataList;

    public BPackageData(String packageData, Boolean delayFlag, Boolean validFlag,
                        LocalDateTime satelliteTime, LocalDateTime insertTime,
                        Long satelliteId, Long packageId, Long taskId) {
        this.packageData = packageData;
        this.delayFlag = delayFlag;
        this.validFlag = validFlag;
        this.satelliteTime = satelliteTime;
        this.insertTime = insertTime;
        this.satelliteId = satelliteId;
        this.packageId = packageId;
        this.taskId = taskId;
    }

    /**
     * 将Timestamp转换为LocalDateTime
     */
    public void setSatelliteTimestamp(Timestamp satelliteTimestamp) {
        this.satelliteTimestamp = satelliteTimestamp;
        if (satelliteTimestamp != null) {
            this.satelliteTime = DateUtil.toLocalDateTime(satelliteTimestamp);
        }
    }

    /**
     * 将Timestamp转换为LocalDateTime
     */
    public void setInsertTimestamp(Timestamp insertTimestamp) {
        this.insertTimestamp = insertTimestamp;
        if (insertTimestamp != null) {
            this.insertTime = DateUtil.toLocalDateTime(insertTimestamp);
        }
    }

}
