package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RUserPermission;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface IRUserPermissionService extends IService<RUserPermission> {

    List<RUserPermission> getAssignInfoByUserId(Long userId,Integer type,List<Long> satIds);

}
