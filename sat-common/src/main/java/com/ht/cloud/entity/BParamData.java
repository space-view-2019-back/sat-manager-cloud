package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.utils.DateUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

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
@NoArgsConstructor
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
     * 实时/延时标志 true-延时 false-实时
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
    @JsonIgnore
    private Long paramId;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * 测控/数传任务id
     * 对应b_telemetry_plan/b_data_transmission_task表id
     */
    private Long taskId;

    /**
     * 包ID，用于自定义参数划分到具体包下面
     */
    @TableField(exist = false)
    private Long packageId;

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
     * TD查询出数据封装的中转星时
     */
    @TableField(exist = false)
    private Timestamp satelliteTimestamp;

    /**
     * TD查询出数据的中转插入时间
     */
    @TableField(exist = false)
    private Timestamp insertTimestamp;

    public BParamData(BParam param, Boolean delayFlag,
                      String rawValue, Double paramValue, String paramValueDetail,
                      LocalDateTime satelliteTime, LocalDateTime insertTime,
                      Long taskId, SaveDataSource saveDataSource) {
        this.delayFlag = delayFlag;
        this.rawValue = rawValue;
        this.paramValue = paramValue;
        this.paramValueDetail = paramValueDetail;
        this.satelliteTime = satelliteTime;
        this.insertTime = insertTime;
        this.paramId = param.getId();
        this.paraCode = param.getParaCode();
        this.satelliteId = param.getSatelliteId();
        this.packageId = param.getPkgId();
        this.taskId = taskId;
        this.saveDataSource = saveDataSource;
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

    @Override
    public String toString() {
        return "BParamData{" +
                "rawValue='" + rawValue + '\'' +
                ", paramValue=" + paramValue +
                ", paramValueDetail='" + paramValueDetail + '\'' +
                ", paraCode='" + paraCode + '\'' +
                '}';
    }
}
