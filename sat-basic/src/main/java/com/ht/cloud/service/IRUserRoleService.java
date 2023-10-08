package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.RUserRole;
import com.ht.cloud.model.entity.SUser;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface IRUserRoleService extends IService<RUserRole> {

    void userAddRole(SUser user, String roleName);
}
