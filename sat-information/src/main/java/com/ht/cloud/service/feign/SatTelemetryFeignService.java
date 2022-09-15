package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.ht.cloud.bo.CommonResponse;

/**
 * 
 * @author WangHuan
 * @date 2021年4月30日
 */
@FeignClient("sat-telemetry")
public interface SatTelemetryFeignService {

    @PostMapping("/telemetryFrame/getFrameQuality")
    public CommonResponse<Object> getFrameQuality(@RequestParam("satelliteId") Long satelliteId, @RequestParam("planId")  Long telemetryPlanId);
    
}
