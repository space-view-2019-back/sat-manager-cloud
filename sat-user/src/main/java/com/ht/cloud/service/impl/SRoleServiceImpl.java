package com.ht.cloud.service.impl;

import com.ht.cloud.entity.SRole;
import com.ht.cloud.dao.mapper.SRoleMapper;
import com.ht.cloud.service.ISRoleService;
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
public class SRoleServiceImpl extends ServiceImpl<SRoleMapper, SRole> implements ISRoleService {
    @Autowired
    private SRoleMapper sRoleMapper;

}
