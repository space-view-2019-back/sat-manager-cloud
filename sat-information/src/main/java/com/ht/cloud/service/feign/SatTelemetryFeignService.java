package com.ht.cloud.service.feign;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BTelemetryPlan;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;


@FeignClient("sat-telemetry")
public interface SatTelemetryFeignService {

    @PostMapping("/paramData/imageGenerate")
    CommonResponse<Object> imageGenerate(@RequestBody BTelemetryPlan telemetryPlan);

    @PostMapping("/alnesOrbitCtl/autoCalc")
    CommonResponse<Object> autoCalc(@RequestParam("telemetryPlanId")  Long  telemetryPlanId);

}
