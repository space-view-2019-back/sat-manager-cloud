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
     * @param satelliteId           卫星id
     * @param title                 标题
     * @param content               内容
     */
    @PostMapping("/subscribe/pushUserSatelliteMsg")
    public void pushUserSatelliteMsg(@RequestParam("satelliteId") Long satelliteId, @RequestParam("title")  String title, @RequestParam("content") String content);


    @PostMapping("/user/taskRemind")
    public void taskRemind(@RequestParam("satId") Long satId, @RequestParam("satName")  String satName);

    
}
