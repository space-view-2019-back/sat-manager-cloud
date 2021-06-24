package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.SRoleMapper;
import com.ht.cloud.entity.SRole;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISRoleService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-06-24
 */
@Service
public class SRoleServiceImpl extends ServiceImpl<SRoleMapper, SRole> implements ISRoleService {

    @Autowired
    private IRedisService redisService;
    
    @Override
    public Long getRoleIdByName(String roleName) {
        Object obj =  redisService.hGet(RedisGlobalConstant.HASH_SMC_TASK_ROLE,roleName);
        if(null == obj) {
          List<SRole> roleList =  lambdaQuery().eq(SRole::getRoleName, roleName).list();
          if(!roleList.isEmpty()) {
              Long roleId = roleList.get(0).getId();
              redisService.hSet(RedisGlobalConstant.HASH_SMC_TASK_ROLE,roleName, roleId.toString());
              return roleId;
          }
          throw new RuntimeException("缺失角色名称，请检查数据库配置：："+roleName);
        }
        return Long.valueOf(obj.toString());
    }

}
