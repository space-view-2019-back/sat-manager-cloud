package com.ht.cloud.service;

import com.ht.cloud.entity.SUser;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-16
 **/

@FeignClient("sat-user")
public interface UserFeignService {
    @GetMapping("/user/loadByUsername")
    SUser loadUserByUsername(@RequestParam String username);
}
