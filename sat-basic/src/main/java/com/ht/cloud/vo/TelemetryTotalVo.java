package com.ht.cloud.vo;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TelemetryTotalVo {

    /**
     * 列表
     */
    private List<BTelemetryPlan> planList;

    /**
     * 已过境
     */
    @Builder.Default
    private Integer endCount = 0;

    /**
     * 正在过境
     */
    @Builder.Default
    private Integer startCount = 0;

    /**
     * 未过境统计
     */
    @Builder.Default
    private Integer unStartCount = 0;

    /**
     * 即将过境
     */
    @Builder.Default
    private Integer soonStartCount = 0;

}
