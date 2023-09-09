package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TelemetryTypeEnum;
import com.ht.cloud.utils.Base64Util;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2023-08-15
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BPackageData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 星上时间，TS
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private Timestamp satelliteTime;

    /**
     * 遥测包数据
     */
    private byte[] data;

    /**
     * data进行Base64Encode之后的数据
     */
    @JsonIgnore
    @TableField(exist = false)
    private byte[] base64Data;

    /**
     * 正确性标识
     * true-正确包
     * false-错误包
     */
    private Boolean valid;

    /**
     * 入库时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private Timestamp insertTime;

    /**
     * b_package表id，TAG
     */
    private Long packageId;

    /**
     * 数据类型，TAG
     * 1-实时遥测
     * 2-延时遥测
     * 3-CAN实时
     * 4-CAN延时
     */
    private TelemetryTypeEnum type;

    /**
     * 校准后星上时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private Timestamp correctedSatelliteTime;

    /**
     * 数据对应的遥测包
     */
    @TableField(exist = false)
    private BPackage bPackage;

    /**
     * 包下面解析出来的数据
     */
    @TableField(exist = false)
    private List<BParamData> paramDataList;

    public BPackageData(byte[] data,
                        Timestamp satelliteTime, Timestamp insertTime,
                        Boolean valid, Long packageId, TelemetryTypeEnum type) {
        this.satelliteTime = satelliteTime;
        this.data = data;
        this.valid = valid;
        this.insertTime = insertTime;
        this.packageId = packageId;
        this.type = type;
    }

    public void setBase64Data(byte[] base64Data) {
        this.base64Data = base64Data;
        this.data = Base64Util.decodeFast(base64Data);
    }

    public DelayFlagEnum getDelayFlagEnum() {
        switch (this.type) {
            case REALTIME:
            case CAN_REALTIME:
                return DelayFlagEnum.REALTIME;
            case DELAYED:
            case CAN_DELAYED:
                return DelayFlagEnum.DELAYED;
        }
        return null;
    }
}
