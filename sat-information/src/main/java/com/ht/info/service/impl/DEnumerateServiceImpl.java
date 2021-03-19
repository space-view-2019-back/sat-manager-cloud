package com.ht.info.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.dao.mapper.DEnumerateMapper;
import com.ht.info.entity.DEnumerate;
import com.ht.info.service.IDEnumerateService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-15
 */
@Service
public class DEnumerateServiceImpl extends ServiceImpl<DEnumerateMapper, DEnumerate> implements IDEnumerateService {

	@Resource
	private RedisTemplate<String, Object> redisTemplate;
	
	@Override
    public DEnumerate getOneByLabel(String label) {
        return this.lambdaQuery().eq(DEnumerate::getLabel, label).one();
    }

	@SuppressWarnings("unchecked")
	@Override
	public Map<String, DEnumerate> getMapEntityByCache() {
		if(!redisTemplate.hasKey(RedisGlobalConstant.ALL_DENUMERATE_ETY_LIST_KEY)) {
			List<DEnumerate> enumerateList = this.lambdaQuery()
	                .eq(DEnumerate::getStatus, 1).orderByAsc(DEnumerate::getLabel, DEnumerate::getSort).list();
			Map<String, DEnumerate> retMap = new HashMap<String, DEnumerate>();
			for (DEnumerate dEnumerate : enumerateList) {
				retMap.put(dEnumerate.getLabel(), dEnumerate);
			}
			redisTemplate.opsForValue().set(RedisGlobalConstant.ALL_DENUMERATE_ETY_LIST_KEY, retMap);
			return retMap;
		}else {
			return  (Map<String, DEnumerate>) redisTemplate.opsForValue().get(RedisGlobalConstant.ALL_DENUMERATE_ETY_LIST_KEY);
		}
	}
}
