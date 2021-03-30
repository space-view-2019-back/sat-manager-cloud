package com.ht.info.service.impl;

import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.info.dao.mapper.BPackageMapper;
import com.ht.info.service.IBPackageService;
import com.ht.info.service.IBParamService;
import com.ht.info.service.IBSatelliteService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-07-01
 */
@Service
public class BPackageServiceImpl extends ServiceImpl<BPackageMapper, BPackage> implements IBPackageService {

	@Resource
	private RedisTemplate<String, Object> redisTemplate;
	
	@Autowired
    public IBParamService paramService;
	
	@Autowired
	public IBSatelliteService satelliteService;
	
	@Override
	public Map<Integer, Map<String, List<BParam>>> getMapEntityByCache() {
		return null;
	}

}
