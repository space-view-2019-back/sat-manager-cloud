package com.ht.cloud.service;

import com.ht.cloud.bo.CommonResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 认证服务远程调用
 * @author: JiachengLai
 * @create: 2021-04-19
 **/
@FeignClient("sat-auth")
public interface AuthFeignService {

    @PostMapping(value = "/oauth/token")
    CommonResponse getAccessToken(@RequestParam Map<String, String> parameters);

}
