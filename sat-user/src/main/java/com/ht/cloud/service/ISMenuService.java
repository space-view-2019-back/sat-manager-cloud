package com.ht.cloud.service;

import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.entity.SMenu;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SUser;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISMenuService extends IService<SMenu> {
    SUser getEntityByCache(Long userId);

    List<MenuBO> getMenuByUserId(Long userId);
}
