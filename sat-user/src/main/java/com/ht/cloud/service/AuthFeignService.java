package com.ht.cloud.service;

import com.ht.cloud.response.Response;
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
    Response getAccessToken(@RequestParam Map<String, String> parameters);

}
