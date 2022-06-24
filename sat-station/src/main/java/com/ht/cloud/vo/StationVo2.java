package com.ht.cloud.vo;

import com.ht.cloud.entity.BTelemetryPlan;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class StationVo2 {

    private Long planned = 0L;

    private Long receive = 0L;

    private BTelemetryPlan planInfo;

    private Long send = 0L;

}
