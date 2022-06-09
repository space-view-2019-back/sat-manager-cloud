package com.ht.cloud.service;

import com.ht.cloud.entity.RRole;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;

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

}
