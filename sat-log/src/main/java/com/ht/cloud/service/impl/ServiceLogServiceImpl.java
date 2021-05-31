package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.dao.mapper.ServiceLogMapper;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.service.IServiceLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-19
 */
@Service
public class ServiceLogServiceImpl extends ServiceImpl<ServiceLogMapper, SServiceLog> implements IServiceLogService {

	@Autowired
	ServiceLogMapper serviceLogMapper;
	
	@Override
	public IPage<SServiceLog> listWithDetailPaging(Page<SServiceLog> pageInfo,
												   LambdaQueryWrapper<SServiceLog> queryWrapper) {
		// TODO Auto-generated method stub
		return serviceLogMapper.listWithDetailPaging(pageInfo,queryWrapper);
	}


	@Override
	public List<SServiceLogBO> queryLogByCondition(Number type, Long typeInfo,LocalDateTime startTime, LocalDateTime endTime, Long satelliteId,Long userId) {
		return serviceLogMapper.queryLogByCondition(type,typeInfo,startTime,endTime,satelliteId,userId);
	}

	@Override
	public List<SServiceLog> keyMessages(Long satelliteId) {
		return serviceLogMapper.keyMessages(satelliteId);
	}


}
