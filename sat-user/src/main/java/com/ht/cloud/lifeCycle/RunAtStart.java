package com.ht.cloud.lifeCycle;

import com.alibaba.fastjson.JSON;
import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.ObjectUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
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

    @Override
    public void run(ApplicationArguments args) throws Exception {
        this.getEntityByCache();
    }

    //缓存用户所拥有的菜单信息到Redis
    public void getEntityByCache() {
        //获取所有userId
        Long userId = null;
        List<SUser> allUser = userService.list();
        for (SUser user : allUser) {
            userId = user.getId();
            List<MenuBO> allMenu = isMenuService.getMenuByUserId(userId);
            Map<Long, List<MenuBO>> userIdMenuMap = allMenu.stream().collect(Collectors.groupingBy(MenuBO::getUserId));
            userIdMenuMap.forEach((useId, menu) -> {
                Map<String, String> menuJsonMap = new HashMap<>();
                menu.stream().collect(Collectors.groupingBy(e -> e.getId().toString()))
                        .forEach((key, value) -> menuJsonMap.put(key, JacksonUtil.toJsonString(value)));
                redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_USER_MENU_USERID, useId), menuJsonMap);
            });
        }
    }
}






