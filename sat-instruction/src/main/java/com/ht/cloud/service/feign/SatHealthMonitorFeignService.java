package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.bo.CommonResponse;

/**
 * 
 * @author WangHuan
 * @date 2021年5月7日
 */
@FeignClient("sat-health-monitor")
public interface SatHealthMonitorFeignService {

    @PostMapping("/check/subscribe")
    CommonResponse<Long> subscribe(@RequestBody CheckSubscribe checkSubscribe);
    
    @PostMapping("/check/cancelSubscribe")
    void cancelSubscribe(@RequestParam("subscribeId") Long subscribeId);

    @PostMapping("param/validateFormula")
    CommonResponse<Boolean> validateFormula(@RequestParam(name = "formula") String formula);

}
