package com.ht.cloud.bo;

import lombok.Data;

@Data
public class ConditionBO {
    private Long satelliteId;
    private Integer searchTimeType;
    private String timeRange;
    private String page;
}
