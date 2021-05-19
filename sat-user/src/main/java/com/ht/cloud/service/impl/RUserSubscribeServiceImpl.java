package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.dao.mapper.RUserSubscribeMapper;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.service.IRUserSubscribeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
@Service
public class RUserSubscribeServiceImpl extends ServiceImpl<RUserSubscribeMapper, RUserSubscribe> implements IRUserSubscribeService {

    @Autowired
    RUserSubscribeMapper userSubscribeMapper;

    @Override
    public List<RUserSubscribeBO> queryUnReadMessage(Long userId) {
        return userSubscribeMapper.queryUnReadMessage(userId);
    }
}
