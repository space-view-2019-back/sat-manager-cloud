package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.RRole;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-05-26
 */
public interface IRRoleService extends IService<RRole> {

    List<RRole> getRoleList();

    List<RRole> getRoleList(Long satelliteId);

    List<RRole> getRoleAssignInfo(Long userId);

    /**
     * 获取角色模板ID下所有的用户ID
     *
     * @param templateId
     * @return
     */
    Set<Long> getUserIdByTemplateId(Long templateId);

    boolean isAdmin(Long userId);

}
