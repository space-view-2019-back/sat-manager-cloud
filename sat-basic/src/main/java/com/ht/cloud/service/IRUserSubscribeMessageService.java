package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.dto.user.QueryUserMessageDTO;
import com.ht.cloud.entity.RUserMessage;
import com.ht.cloud.entity.RUserSubscribeMessage;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
public interface IRUserSubscribeMessageService extends IService<RUserSubscribeMessage> {
    IPage<RUserSubscribeBO> queryUnReadMessage(Page<RUserSubscribeBO> page, Long userId);

    List<RUserSubscribeMessage> queryUserUnreadMessage(Long userId);

    List<RUserMessage>  getUserMessage(QueryUserMessageDTO query);
}
