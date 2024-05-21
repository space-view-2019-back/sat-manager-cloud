package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RUserSubscribeMessageMapper;
import com.ht.cloud.model.bo.RUserSubscribeBO;
import com.ht.cloud.model.dto.user.QueryUserMessageDTO;
import com.ht.cloud.model.dto.user.QueryUserScreenMessageDTO;
import com.ht.cloud.model.entity.RUserMessage;
import com.ht.cloud.model.entity.RUserSubscribeMessage;
import com.ht.cloud.service.IRUserSubscribeMessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
@Service
public class RUserSubscribeMessageServiceImpl extends ServiceImpl<RUserSubscribeMessageMapper, RUserSubscribeMessage> implements IRUserSubscribeMessageService {
    @Autowired
    RUserSubscribeMessageMapper userSubscribeMessageMapper;

    @Override
    public IPage<RUserSubscribeBO> queryUnReadMessage(Page<RUserSubscribeBO> page, Long userId) {
        return userSubscribeMessageMapper.queryUnReadMessage(page, userId);
    }

    @Override
    public List<RUserSubscribeMessage> queryUserUnreadMessage(Long userId) {
        return userSubscribeMessageMapper.queryUserUnreadMessage(userId);
    }

    @Override
    public List<RUserMessage> getUserMessage(QueryUserMessageDTO query) {
        return userSubscribeMessageMapper.getUserMessage(query);
    }

    @Override
    public List<RUserMessage> getUserScreenMessage(QueryUserScreenMessageDTO query) {
        return userSubscribeMessageMapper.getUserScreenMessage(query);
    }

}
