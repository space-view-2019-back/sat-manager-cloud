package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.AuthFeignService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

    @Autowired
    SUserMapper userMapper;

    @Autowired
    AuthFeignService authFeignService;

    @Autowired
    IRedisService redisService;

    @Override
    public List<SUser> queryAllUser(Page<SServiceLog> pageInfo) {
        return userMapper.queryAllUser(pageInfo);
    }

    @Override
    public List<SUser> getUser(Long roleId) {
        return userMapper.getUser(roleId);
    }
    
    @Override
    public Page<SUser> listPage(QueryUserDTO query) {
        return userMapper.listPage(query);
    }

    @Override
    public List<String> getUserSourceList() {
        // TODO Auto-generated method stub
         return userMapper.getUserSourceList();
    }
}
