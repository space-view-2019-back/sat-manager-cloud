package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.SPermissionBO;
import com.ht.cloud.entity.SPermission;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISPermissionService extends IService<SPermission> {

    List<SPermissionBO> queryAllPermissionAndMenu();
}
