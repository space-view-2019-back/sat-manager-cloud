package com.ht.cloud.service.feign;

import com.ht.cloud.entity.SUser;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @program: sat-manager-cloud
 * @description: sat-auth feign service
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

@FeignClient("sat-auth")
public interface SatAuthUserFeignService {
    @PostMapping("/user/getUserInfo")
    SUser getUserInfo(@RequestParam("token") String token);
}
