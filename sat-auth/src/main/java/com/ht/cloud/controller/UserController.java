package com.ht.cloud.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.feign.SatUserUserFeignService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 用户Controller
 * @author: JiachengLai
 * @create: 2022-06-09
 **/

@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Autowired
    private SatUserUserFeignService satUserUserFeignService;

    /**
     * 用户登录
     */
    @PostMapping("/login")
    public CommonResponse<?> login(@RequestBody SUser user) {
        CommonResponse<SUser> response = this.satUserUserFeignService.login(user);
        if (!response.isStatus()) {
            return response;
        }
        /* 取出接口返回用户信息 */
        user = response.getInfo();

        /* 用户登录 */
        StpUtil.login(user.getId());

        /* 将用户信息存储到Session中 */
        StpUtil.getSession().set("userInfo", user);

        /* 获取当前登录用户Token，并返还给前端 */
        Map<String, String> tokenMap = new HashMap<>();
        tokenMap.put("token", StpUtil.getTokenInfo().getTokenValue());
        return CommonResponse.success(tokenMap);
    }

    /**
     * 获取当前登录用户的信息
     */
    @PostMapping(value = "/getUserInfo")
    public SUser getUserInfo(@RequestParam("token") String token) {
        Object loginId = com.ht.cloud.utils.StpUtil.getLoginIdByToken(token);
        return com.ht.cloud.utils.StpUtil.getUserInfo(loginId);
    }
}
