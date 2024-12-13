package com.ht.cloud.service.feign;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BTelemetryPlan;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;


@FeignClient("sat-telemetry-statistics")
public interface SatTelemetryFeignService {

    @PostMapping("/paramData/imageGenerate")
    CommonResponse<Object> imageGenerate(@RequestBody BTelemetryPlan telemetryPlan);

}
