package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;

@FeignClient("sat-health-monitor")
public interface SatHealthMonitorFeignService {

    /**
     * 刷新健康判读的规则内存
     */
    @PostMapping("/paramRule/resetCache")
    public CommonResponse<Object> resetHealthMonitorCache();

}
