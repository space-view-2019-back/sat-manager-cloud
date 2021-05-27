package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.entity.BDingTalkRobot;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface IBDingTalkRobotService extends IService<BDingTalkRobot> {

    /**
     * 自动匹配对应的钉钉机器人发送钉钉消息
     * 
     * @param msg
     *            消息对象
     * @return true 匹配发送成功 false 匹配发送失败
     */
    boolean sendDingTalkMessage(DingTalkMessage msg);
}
