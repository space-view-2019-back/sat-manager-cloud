package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.ISUserService;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {
    @Autowired
    private SUserMapper userMapper;

    @Override
    public Integer isExist(Wrapper<SUser> queryWrapper) {
        return userMapper.isExist(queryWrapper);
    }

	@Override
	public List<SUser> getUserByRoleId(Long roleId) {
		return userMapper.getUserByRoleId(roleId);
	}

}
