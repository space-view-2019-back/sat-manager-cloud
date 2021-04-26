package com.ht.cloud.service.impl;

import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.dao.mapper.SMenuMapper;
import com.ht.cloud.service.*;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class SMenuServiceImpl extends ServiceImpl<SMenuMapper, SMenu> implements ISMenuService {
    @Autowired
    IRedisService redisService;
    @Autowired
    ISRoleService roleService;
    @Autowired
    IRUserRoleService userRoleService;
    @Autowired
    IRRolePermissionService rolePermissionService;
    @Autowired
    ISPermissionService permissionService;
    @Autowired
    ISMenuService menuService;
    @Autowired
    SMenuMapper menuMapper;



    //缓存用户所拥有的菜单信息到Redis
    @Override
    public SUser getEntityByCache(Long userId) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_EN_NAME, userId);
        Object redisObj = redisService.get(redisKey);
        if (ObjectUtils.isEmpty(redisObj)) {
            List<MenuBO> menu = getMenuByUserId(userId);
            String objJson = JacksonUtil.toJsonString(menu);
            redisService.set(redisKey, redisObj);
            redisService.set(String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_EN_NAME, userId), objJson);
            //return objJson;
        }
        return JacksonUtil.parseObject(redisObj.toString(), SUser.class);
    }

    @Override
    public  List<MenuBO> getMenuByUserId(Long userId) {
        List<MenuBO> menu = menuMapper.getMenuByUserId(userId);
        return menu;
    }
}

