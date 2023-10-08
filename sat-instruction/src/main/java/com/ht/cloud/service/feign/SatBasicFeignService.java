package com.ht.cloud.service.feign;

import com.ht.cloud.model.entity.SUser;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @program: sat-manager-cloud
 * @description: sat-basic feign service
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

@FeignClient("sat-basic")
public interface SatBasicFeignService {
    @PostMapping("/user/getUserInfo")
    SUser getUserInfo(@RequestParam("token") String token);
}
