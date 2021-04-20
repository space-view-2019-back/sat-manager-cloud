package com.ht.cloud.service.impl;

import com.ht.cloud.entity.SUser;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.service.ISUserService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

    @Autowired
    SUserMapper userMapper;
    @Override
    public void resetPassword(Long id, String newPassword) {
        userMapper.resetPassword(id,newPassword);
        return;
    }

    @Override
    public SUser getUserInfo(String userCode, String password) {
        SUser user = userMapper.getUserInfo(userCode,password);
        return user;
    }


}
