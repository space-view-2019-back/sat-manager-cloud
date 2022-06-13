package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SMenuMapper;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.service.*;
import com.ht.cloud.vo.SelectVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
    ISMenuService menuService;
    
    @Autowired
    private SMenuMapper menuMapper;


    @Override
    public  List<SMenu> getMenuByUserId(Long userId) {
        List<SMenu> menu = menuMapper.getMenuByUserId(userId);
        return menu;
    }

    @Override
    public List<SelectVO> getCatalogueList() {
        List<SelectVO> ret = new ArrayList<>();
        List<SMenu> menuList = list();
        Map<Long, List<SMenu>> subMenuList = menuList.stream().filter(item -> ObjectUtil.isNotEmpty(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        menuList.stream().filter(item -> ObjectUtil.isEmpty(item.getParentId()) && StrUtil.isEmpty(item.getUrl())).forEach(mainItem -> {
            SelectVO mainVo = new SelectVO(mainItem.getName(), mainItem.getId().toString());
            putCatalogueList(subMenuList, mainVo, mainItem);
            ret.add(mainVo);
        });
        return ret;
    }

    private void putCatalogueList(Map<Long, List<SMenu>> menuGoupList, SelectVO selectVo, SMenu menu) {
        List<SMenu> checkList = menuGoupList.get(menu.getParentId());
        if (CollectionUtil.isNotEmpty(checkList)) {
            checkList.stream().forEach(subMenu -> {
                SelectVO subVo = new SelectVO(subMenu.getName(), subMenu.getId().toString());
                selectVo.getChildren().add(subVo);
                //递归嵌套
                putCatalogueList(menuGoupList, subVo, subMenu);
            });
        }
    }
    
}

