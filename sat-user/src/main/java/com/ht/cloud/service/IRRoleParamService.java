package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RRoleParam;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface IRRoleParamService extends IService<RRoleParam> {

    List<String> getAssignInfoByRoleId(Long roleId);

    List<String> getAssignInfoByRoleIds(List<Long> roleIds);

    Set<String> getAssignByRRoleIds(List<Long> roleIds);

    Set<String> getAssignInfoByUserId(Long userId, List<Long> satelliteIds);

    Set<String> getAssignInfoByUserId(Long userId, boolean onlySat, List<Long> satelliteIds);

    void deleteRoleSatParam(Long roleId);


}
