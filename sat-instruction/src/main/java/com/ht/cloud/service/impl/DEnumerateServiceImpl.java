package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.DEnumerateMapper;
import com.ht.cloud.model.entity.DEnumerate;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * @author WangHuan
 * @date 2021年4月28日
 */
@Service
public class DEnumerateServiceImpl extends ServiceImpl<DEnumerateMapper, DEnumerate> implements IDEnumerateService {

    @Resource
    private IRedisService redisService;

    @Override
    public DEnumerate getOneByLabel(String label) {
        return this.lambdaQuery().eq(DEnumerate::getLabel, label).one();
    }

    @Override
    public DEnumerate getEntityByCache(String label) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_DENUMERATE_LABLE, label);
        Object redisObj = redisService.get(redisKey);
        if (ObjectUtils.isEmpty(redisObj)) {
            DEnumerate ety = this.lambdaQuery().eq(DEnumerate::getLabel, label).one();
            redisService.set(redisKey, JacksonUtil.toJsonString(ety));
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), DEnumerate.class);
    }

    @Override
    public Map<String, Long> get8511SateCodeCfgMap() {
        return JacksonUtil.jsonToMap(getOneByLabel("SATELLITE_LIST_8511").getValue(), String.class, Long.class);
    }

    @Override
    public Map<Long, String> get8511SateIdCfgMap() {
        Map<String, Long> sateCfgMap = get8511SateCodeCfgMap();
        Map<Long, String> retMap = new HashMap<>();
        sateCfgMap.forEach((catalogNumber, sateId) -> {
            retMap.put(sateId, catalogNumber);
        });
        return retMap;
    }
}
