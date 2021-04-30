package com.ht.cloud.bo;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

@Data
@EqualsAndHashCode(callSuper = false)
public class RStationDetailBO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private Long id;

    /**
     * b_station表id
     */
    private Long stationId;
    /**
     * 地面站名称
     */
    private String name;

    /**
     * 仰角范围-最低仰角
     */
    private Double minElevation;

    /**
     * 仰角范围-最高仰角
     */
    private Double maxElevation;

    /**
     * 频段(各频段之间以'|'分隔)
     */
    private String frequencyChannel;

    /**
     * 地面站功能(各功能之间以'|'分隔)
     */
    private String function;

    /**
     * G/T(db/k)
     */
    private Double gPerT;

    /**
     * EIRP(dbw)
     */
    private Double eirp;

    /**
     * 接收灵敏度(dbm)
     */
    private Double receiverSensitivity;

    /**
     * 天线增益(dbi)
     */
    private Double antennaGain;
}
