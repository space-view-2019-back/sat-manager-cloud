package com.ht.cloud.service.feign;

import com.ht.cloud.model.bo.CheckSubscribe;
import com.ht.cloud.model.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @author WangHuan
 * @date 2021年4月30日
 */
@FeignClient("sat-telemetry-processing")
public interface SatTelemetryConsumerFeignService {

    @PostMapping("/check/subscribe")
    CommonResponse<Long> subscribe(@RequestBody CheckSubscribe checkSubscribe);

    @PostMapping("/check/cancelSubscribe")
    void cancelSubscribe(@RequestParam("subscribeId") Long subscribeId);

    @PostMapping("/telemetryFrame/getFrameQuality")
    CommonResponse<Object> getFrameQuality(@RequestParam("satelliteId") Long satelliteId, @RequestParam("planId") Long telemetryPlanId);

}
