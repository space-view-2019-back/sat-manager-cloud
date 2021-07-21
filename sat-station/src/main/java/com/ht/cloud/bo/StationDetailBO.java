package com.ht.cloud.bo;

import lombok.Data;

@Data
public class StationDetailBO {
    /**
     * 地面站频段
     */
    private String frequencyChannel;
    /**
     * 地面站频段功能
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
    /**
     * 频段最低仰角
     */
    private Double minElevation;
    /**
     * 频段最高仰角
     */
    private Double maxElevation;
}
