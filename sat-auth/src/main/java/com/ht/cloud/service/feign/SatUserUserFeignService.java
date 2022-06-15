package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SUser;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-16
 **/

@FeignClient("sat-user")
public interface SatUserUserFeignService {
    @PostMapping("/user/login")
    CommonResponse<SUser> login(@RequestBody SUser user);
}
