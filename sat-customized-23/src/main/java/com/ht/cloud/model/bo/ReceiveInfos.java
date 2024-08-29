package com.ht.cloud.model.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReceiveInfos {

    /**
     * 地面站名称
     */
    private String stationName;
    /**
     * 过境总数
     */
    @Builder.Default
    private Integer totalCount = 0;
    /**
     * 已过境计划数
     */
    @Builder.Default
    private Integer passedCount = 0;

    /**
     * 未过境计划数
     */
    @Builder.Default
    private Integer remainedCount = 0;

    public ReceiveInfos(String stationName) {
        this.stationName = stationName;
    }


    public Integer getTotalCount() {
        return passedCount+remainedCount;
    }


}