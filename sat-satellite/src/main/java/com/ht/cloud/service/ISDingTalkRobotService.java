package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SDingTalkRobot;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
public interface ISDingTalkRobotService extends IService<SDingTalkRobot> {

	IPage<SDingTalkRobot> listWithDetailPaging(Page<SDingTalkRobot> pageInfo,
			LambdaQueryWrapper<SDingTalkRobot> queryWrapper);

}
