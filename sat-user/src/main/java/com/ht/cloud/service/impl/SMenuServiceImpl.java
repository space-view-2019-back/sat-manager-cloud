package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.SMenuMapper;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.service.IRUserRoleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MenuUtil;
import com.ht.cloud.vo.MenuVO;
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
    private IRedisService redisService;

    @Autowired
    private IRUserRoleService userRoleService;

    @Autowired
    private ISMenuService menuService;

    @Autowired
    private SMenuMapper menuMapper;


    @Override
    public List<SelectVO> getCatalogueList() {
        List<SelectVO> ret = new ArrayList<>();
        List<SMenu> menuList = list();
        Map<Long, List<SMenu>> subMenuList = menuList.stream().filter(item -> !MenuUtil.isRootParent(item.getParentId())).collect(Collectors.groupingBy(SMenu::getParentId));
        menuList.stream().filter(item -> MenuUtil.isRootParent(item.getParentId()) && StrUtil.isEmpty(item.getUrl())).forEach(mainItem -> {
            SelectVO mainVo = new SelectVO(mainItem.getName(), mainItem.getId().toString());
            putCatalogueList(subMenuList, mainVo, mainItem);
            ret.add(mainVo);
        });
        return ret;
    }

    private void putCatalogueList(Map<Long, List<SMenu>> menuGoupList, SelectVO selectVo, SMenu menu) {
        List<SMenu> checkList = menuGoupList.get(menu.getId());
        if (CollectionUtil.isNotEmpty(checkList)) {
            checkList.stream().forEach(subMenu -> {
                SelectVO subVo = new SelectVO(subMenu.getName(), subMenu.getId().toString());
                selectVo.getChildren().add(subVo);
                //递归嵌套
                putCatalogueList(menuGoupList, subVo, subMenu);
            });
        }
    }

    @Override
    public List<MenuVO> getAuthMenuList(Long userId) {
        Object redisObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_USER_MENU, userId.toString());
        if (ObjectUtil.isEmpty(redisObj)) {
            List<MenuVO> authMenus = menuMapper.getAuthMenuList(userId);
            Map<Long, List<MenuVO>> menuGroupMap = authMenus.stream().filter(item -> !MenuUtil.isRootParent(item.getParentId())).collect(Collectors.groupingBy(MenuVO::getParentId));
            List<MenuVO> retList = authMenus.stream().filter(item -> MenuUtil.isRootParent(item.getParentId())).collect(Collectors.toList());
            retList.forEach(mainItem -> {
                putMenuList(menuGroupMap, mainItem);
            });
            redisService.hSet(RedisGlobalConstant.HASH_SMC_USER_MENU, userId.toString(), JacksonUtil.toJsonString(retList));
            return retList;
        }
        return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<MenuVO>>() {
        });
    }

    private void putMenuList(Map<Long, List<MenuVO>> menuGroupMap, MenuVO menu) {
        List<MenuVO> checkList = menuGroupMap.get(menu.getId());
        if (CollectionUtil.isNotEmpty(checkList)) {
            menu.setChildren(checkList);
            checkList.stream().forEach(subMenu -> {
                //递归嵌套
                putMenuList(menuGroupMap, subMenu);
            });
        }
    }
}

