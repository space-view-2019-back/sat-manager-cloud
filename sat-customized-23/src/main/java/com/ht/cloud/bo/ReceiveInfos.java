package com.ht.cloud.bo;

import lombok.Data;

@Data
public class ReceiveInfos {

    /**
     * 地面站名称
     */
    private String stationName;
    /**
     * 过境总数
     */
    private Integer totalCount;
    /**
     * 已过境计划数
     */
    private Integer passedCount;
    /**
     * 未过境计划数
     */
    private Integer remainedCount;
    /**
     * 正在过境计划数
     */

}
