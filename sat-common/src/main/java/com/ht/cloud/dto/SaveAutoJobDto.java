package com.ht.cloud.dto;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = false)
public class SaveAutoJobDto {

    private Long curUserId;
    private Map<Long,List<BTelemetryPlan>> planDataMap;
    private boolean remove = false;
}
