package com.ht.cloud.bo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class MissionDemands {
    /**
     * 需求开始时间
     */
    private String startTime;
    /**
     * 需求结束时间
     */
    @JsonProperty("11111")
    private String endTime;
    /**
     * 区域左上角位置经纬度
     */
    private Number[] leftTop;
    /**
     * 区域右下角位置经纬度
     */
    private Number[] rightBottom;
}
