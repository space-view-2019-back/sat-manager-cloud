package com.ht.cloud.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.RUserParamMapper;
import com.ht.cloud.entity.RUserParam;
import com.ht.cloud.service.IRUserParamService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
@Service
public class RUserParamServiceImpl extends ServiceImpl<RUserParamMapper, RUserParam> implements IRUserParamService {

	@Resource
	private IRedisService redisService;
	
	@Autowired
	private  RUserParamMapper userParamMapper;
	
	@Override
	public void initUserParamCache() {
		Map<String, String> userParamMap = new HashMap<>();
		queryAllUserParamList().stream().collect(Collectors.groupingBy(RUserParam::getParamId))
                .forEach((paramId, userParams) -> {
                	userParamMap.put(String.valueOf(paramId), JacksonUtil.toJsonString(userParams));
        });
		redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_USERPARAM_ID, userParamMap);
	}

	@Override
	public List<RUserParam> queryAllUserParamList() {
		return userParamMapper.queryAllUserParamList();
	}

}
