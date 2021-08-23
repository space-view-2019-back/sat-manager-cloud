package com.ht.cloud.service.impl;

import com.ht.cloud.entity.RUserSubscribeMessage;
import com.ht.cloud.dao.mapper.RUserSubscribeMessageMapper;
import com.ht.cloud.service.IRUserSubscribeMessageService;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
@Service
@DS("pgtest")
public class RUserSubscribeMessageServiceImpl extends ServiceImpl<RUserSubscribeMessageMapper, RUserSubscribeMessage> implements IRUserSubscribeMessageService {

}
