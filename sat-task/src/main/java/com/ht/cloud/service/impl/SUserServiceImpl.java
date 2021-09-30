package com.ht.cloud.service.impl;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.ISUserService;

import cn.hutool.core.util.ObjectUtil;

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
    
    private Map<Long,SUser> satMap =Collections.synchronizedMap(new HashMap<>());
    

    @Override
    public Integer isExist(Wrapper<SUser> queryWrapper) {
        return userMapper.isExist(queryWrapper);
    }

	@Override
	public List<SUser> getUserByRoleId(Long roleId) {
		return userMapper.getUserByRoleId(roleId);
	}

    @Override
    public SUser getUser(Long id) {
        if(ObjectUtil.isEmpty(id)) 
            return null;
        SUser ety = satMap.get(id) ;
        if(ObjectUtil.isEmpty(ety)) {
            ety = getById(id);
            ety.setPassword(null);
            ety.setUsername(null);
            satMap.put(id, ety);
            return ety;
        }
        return ety;
    }

}
