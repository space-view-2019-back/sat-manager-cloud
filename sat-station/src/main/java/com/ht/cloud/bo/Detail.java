package com.ht.cloud.bo;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

@Data
@EqualsAndHashCode(callSuper = false)
public class Detail implements Serializable {
    /**
     * 频段(各频段之间以'、'分隔)
     */
    private String frequencyChannel;
    /**
     * 地面站功能(各功能之间以'|'分隔)
     */
    private String function;
    /**
     * G/T(db/k)
     */
    @JsonAlias("gPerT")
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
     * 仰角范围-最低仰角
     */
    private Double minElevation;
    /**
     * 仰角范围-最高仰角
     */
    private Double maxElevation;
}
