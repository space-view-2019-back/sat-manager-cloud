package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.model.entity.SUser;
import com.ht.cloud.service.ISUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-06-15
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

    @Autowired
    private SUserMapper userMapper;
    
    @Override
    public String getSendDirectlyUser() {
         return userMapper.getSendDirectlyUser();
    }

}
