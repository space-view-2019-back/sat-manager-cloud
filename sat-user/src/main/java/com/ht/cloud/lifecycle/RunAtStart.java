package com.ht.cloud.lifecycle;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IRedisService redisService;
    @Autowired
    ISMenuService isMenuService;
    @Autowired
    ISUserService userService;
    @Autowired
    IRUserSubscribeService userSubscribeService;
    @Autowired
    ISServiceLogService serviceLogService;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        this.cacheUserMenu();
        this.cacheUserParam();
        this.cacheUser();
//        this.cacheData();
    }

//    private void cacheData() {
//        CacheUtil.initParamRuleMap();
//    }

    //缓存用户所拥有的菜单信息到Redis
    public void cacheUserMenu() {
        //获取所有userId
        List<SUser> allUser = userService.list();
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_MENU);
        Map<String, String> userIdMenuMap = new HashMap<>();
        for (SUser user : allUser) {
            Long userId = user.getId();
            List<SMenu> allMenu = isMenuService.getMenuByUserId(userId);
            userIdMenuMap.put(userId.toString(),allMenu.toString());
        }
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_MENU,userIdMenuMap);
    }

    //缓存用户订阅信息到Redis
    public void cacheUserParam() {
        //获取所有userId
        Long userId = null;
        List<SUser> allUser = userService.list();
        redisService.del(RedisGlobalConstant.HASH_SMC_USER_USERPARAM);
        Map<String,String> userSubScribeMap  = new HashMap<>();
        for (SUser user : allUser) {
            userId = user.getId();
            List<RUserSubscribe> allSubscribe = userSubscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).list();
            if (allSubscribe.size() > 0) {
                userSubScribeMap.put(userId.toString(),allSubscribe.toString());
            }
        }
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USERPARAM, userSubScribeMap);
    }

    //缓存用户到Redis
    public void cacheUser() {
        List<SUser> userList = userService.list();
        Map<String, String> userMap = new HashMap<>();
        userList.forEach(user -> {
            userMap.put(String.valueOf(user.getId()), JacksonUtil.toJsonString(user));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_USER_USER, userMap);
    }
}
