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
     * 刷新用户订阅参数缓存
     */
    @RequestMapping("/param/initUserParamCache")
    void initUserParamCache();

    /**
     * 刷新健康判读的规则内存
     */
    @PostMapping("/paramRule/resetCache")
    CommonResponse<Object> resetHealthMonitorCache();

}
