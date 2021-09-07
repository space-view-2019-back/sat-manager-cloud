package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BProviderFrameConfigMapper;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.service.IBProviderFrameConfigService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
@Service
public class BProviderFrameConfigServiceImpl extends ServiceImpl<BProviderFrameConfigMapper, BProviderFrameConfig>
    implements IBProviderFrameConfigService {

    @Autowired
    private IRedisService redisService;

    @Override
    public List<BProviderFrameConfig> getConfig(BProvider provider) {
//        Object cfgObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_PROVIDER_CONFIG,
//            provider.getEnName());
//        if (null == cfgObj) {
//            List<BProviderFrameConfig> cfgList =
//                lambdaQuery().eq(BProviderFrameConfig::getProviderId, provider.getId()).list();
//            redisService.hSet(RedisGlobalConstant.HASH_SMC_INFORMATION_PROVIDER_CONFIG,
//                String.valueOf(provider.getEnName()), JacksonUtil.toJsonString(cfgList));
//            return cfgList;
//        }
//        return JacksonUtil.parseObject(cfgObj.toString(), new TypeReference<List<BProviderFrameConfig>>() {});
        return lambdaQuery().eq(BProviderFrameConfig::getProviderId, provider.getId()).list();
    }

}
