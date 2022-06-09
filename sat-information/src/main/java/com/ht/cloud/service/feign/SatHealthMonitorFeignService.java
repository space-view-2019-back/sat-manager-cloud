package com.ht.cloud.service.feign;

import java.time.LocalDateTime;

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

    /**
     * 通知健康判读微服务，生成对应的观测消息
     * 
     * @param satelliteId
     *            卫星id
     * @param satelliteName
     *            卫星名称
     * @param startTime
     *            入境时间
     * @param endTime
     *            出境时间
     */
    @PostMapping("/observeLog/generate")
    public void observeLogGenerate(@RequestParam("satelliteId") Long satelliteId,
        @RequestParam("satelliteName") String satelliteName, @RequestParam("startTime") LocalDateTime startTime,
        @RequestParam("endTime") LocalDateTime endTime);
    
    @PostMapping("/check/subscribe")
    public CommonResponse<Long> subscribe(@RequestBody CheckSubscribe checkSubscribe);
    
    @PostMapping("/check/cancelSubscribe")
    public void cancelSubscribe(@RequestParam("subscribeId") Long subscribeId);

}
