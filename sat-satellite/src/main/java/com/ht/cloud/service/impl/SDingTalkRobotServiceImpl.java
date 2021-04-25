package com.ht.cloud.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SDingTalkRobotMapper;
import com.ht.cloud.entity.SDingTalkRobot;
import com.ht.cloud.service.ISDingTalkRobotService;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
@Service
public class SDingTalkRobotServiceImpl extends ServiceImpl<SDingTalkRobotMapper, SDingTalkRobot> implements ISDingTalkRobotService {
	
	@Autowired
	SDingTalkRobotMapper dingTalkRobotMapper;
	
	@Override
	public IPage<SDingTalkRobot> listWithDetailPaging(Page<SDingTalkRobot> pageInfo,
			LambdaQueryWrapper<SDingTalkRobot> queryWrapper) {
		return dingTalkRobotMapper.listWithDetailPaging(pageInfo,queryWrapper);
	}

}
