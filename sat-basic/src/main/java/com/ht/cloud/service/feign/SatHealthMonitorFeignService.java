package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * @author LJH
 * @date 2021年5月13日
 */
@FeignClient("sat-health-monitor")
public interface SatHealthMonitorFeignService {

    /**
     * 初始化遥测参数规则
     * @return
     */
    @PostMapping("/param/refreshTelemetryRule")
    CommonResponse<Object> refreshTelemetryRule();

}
