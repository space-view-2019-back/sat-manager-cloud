package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.dao.mapper.SMenuMapper;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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


    @Override
    public  List<MenuBO> getMenuByUserId(Long userId) {
        List<MenuBO> menu = menuMapper.getMenuByUserId(userId);
        return menu;
    }
}

