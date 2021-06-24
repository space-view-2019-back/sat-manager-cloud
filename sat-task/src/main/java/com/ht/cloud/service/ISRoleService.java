package com.ht.cloud.service;

import com.ht.cloud.entity.SRole;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-06-24
 */
public interface ISRoleService extends IService<SRole> {
    
    Long getRoleIdByName(String roleName);
    
}
