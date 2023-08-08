package com.ht.cloud.satoken;

import cn.dev33.satoken.stp.StpInterface;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IRedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 自定义权限验证接口扩展
 * @author: JiachengLai
 * @create: 2022-06-10
 **/

@Component
public class StpInterfaceImpl implements StpInterface {

    @Autowired
    private IRedisService redisService;

    /**
     * 返回一个账号所拥有的权限码集合
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return (List<String>) redisService.hGet(RedisGlobalConstant.HASH_SMC_BASIC_USER_RESOURCE_CODE, loginId.toString());
    }

    /**
     * 返回一个账号所拥有的角色标识集合
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return new ArrayList<>();
    }
}
