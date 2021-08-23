package com.ht.cloud.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.ISUserService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
@DS("pgtest")
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

}
