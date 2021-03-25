package com.ht.info.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.info.constant.RedisGlobalConstant;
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
		
		List<BSatellite> satelliteList = satelliteService.list();
		for (BSatellite satellite : satelliteList) {
            /* key-包的pkgFlag，value-包对应的参数List */
            Map<String, List<BParam>> pkgFlagBParamListMap = new HashMap<>();
            List<BPackage> bPkgList = lambdaQuery().eq(BPackage::getSatelliteId, satellite.getId()).list();
            for (BPackage bPkg : bPkgList) {
                String pkgFlag = bPkg.getPkgFlag();
                String pkgCode = bPkg.getPkgCode();
                List<BParam> bParamList = paramService.lambdaQuery()
                        .likeRight(BParam::getParaCode, pkgCode).eq(BParam::getSatelliteId, satellite.getId()).list();
                pkgFlagBParamListMap.put(pkgFlag, bParamList);
                String redisKey = String.format(RedisGlobalConstant.ALL_SATELLITE_PKG_PARAM_KEY, satellite.getId());
                redisTemplate.opsForValue().set(redisKey, pkgFlagBParamListMap);
                Map<String, BParam> paraCodeParamInfoMap = new HashMap<>();
                bParamList.forEach(item -> {
                    paraCodeParamInfoMap.put(item.getParaCode(), item);
                });
                String redisParamKey = String.format(RedisGlobalConstant.ALL_SATELLITE_PARAM_KEY, satellite.getId());
                redisTemplate.opsForValue().set(redisParamKey, pkgFlagBParamListMap);
            }
		}
		return null;
	}

}
