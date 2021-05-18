package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BDingTalkRobot;
import com.ht.cloud.bo.DingTalkMessage;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface IBDingTalkRobotService extends IService<BDingTalkRobot> {

	boolean sendDingTalkMessage(DingTalkMessage msg);
}
