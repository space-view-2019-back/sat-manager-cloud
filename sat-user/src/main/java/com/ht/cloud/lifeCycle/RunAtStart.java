package com.ht.cloud.lifeCycle;

import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.constant.RedisGlobalConstant;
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
            userIdMenuMap.forEach((uId, menuList) -> {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_USER_MENU,uId.toString(),JacksonUtil.toJsonString(menuList));
            });
        }
    }
}






