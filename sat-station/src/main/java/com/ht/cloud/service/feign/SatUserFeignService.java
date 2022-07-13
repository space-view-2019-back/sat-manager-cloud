package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Set;

@FeignClient("sat-user")
public interface SatUserFeignService {

    @PostMapping("/user/getUserIdByResource")
    Set<Long> getUserIdByResource(@RequestParam("resourceCode") String resourceCode);
}
