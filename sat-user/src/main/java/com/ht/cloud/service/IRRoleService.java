package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RRole;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2022-05-26
 */
public interface IRRoleService extends IService<RRole> {

    List<RRole> getRoleList();

    List<RRole> getRoleAssignInfo(Long userId);

}
