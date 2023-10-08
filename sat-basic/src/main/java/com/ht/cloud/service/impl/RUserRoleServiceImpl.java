package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RUserRoleMapper;
import com.ht.cloud.model.entity.RUserRole;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.model.enums.UserStatusEnum;
import com.ht.cloud.service.IRUserRoleService;
import com.ht.cloud.service.ISRoleTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class RUserRoleServiceImpl extends ServiceImpl<RUserRoleMapper, RUserRole> implements IRUserRoleService {

    @Autowired
    private ISRoleTemplateService roleTemplateService;

    @Override
    public void userAddRole(SUser user, String roleName) {
        saveBatch(
                roleTemplateService.getRoleIds(roleName).stream().map(item -> new RUserRole(null, user.getId(), item, UserStatusEnum.ENABLED)).collect(Collectors.toList())
        );
    }
}
