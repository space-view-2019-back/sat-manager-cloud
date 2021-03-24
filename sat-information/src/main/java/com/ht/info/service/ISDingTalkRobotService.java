package com.ht.info.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.DingTalkMessage;
import com.ht.info.entity.SDingTalkRobot;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface ISDingTalkRobotService extends IService<SDingTalkRobot> {

	
	void sendDingTalkMessage(DingTalkMessage msg);
}
