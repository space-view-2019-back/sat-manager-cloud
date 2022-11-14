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
    private Integer endCount;

    /**
     * 正在过境
     */
    private Integer startCount;

    /**
     * 未过境统计
     */
    private Integer unStartCount;

    /**
     * 即将过境
     */
    private Integer soonStartCount;

}
