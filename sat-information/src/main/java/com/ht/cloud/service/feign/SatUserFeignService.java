package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 
 * @author WangHuan
 * @date 2021年4月30日
 */
@FeignClient("sat-user")
public interface SatUserFeignService {

    /**
     * 推送用户订阅卫星信息,内部调用,不允许外部调用
     *
     * @param satelliteId
     *            卫星id
     * @param type
     *            消息类型 1-卫星过境 2-卫星出境
     */
    @PostMapping("/subscribe/pushUserSatelliteMsg")
    public void pushUserSatelliteMsg(@RequestParam("satelliteId") Long satelliteId, @RequestParam("type") Integer type);

}
