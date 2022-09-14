package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private IRedisService redisService;

    @Override
    public BSatellite getSatellite(Long id) {
        Object obj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, id.toString());
        if (ObjectUtil.isEmpty(obj)) {
            BSatellite satellite = getById(id);
            if (ObjectUtil.isEmpty(satellite)) {
                return new BSatellite();
            }
            redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, id.toString(), JacksonUtil.toJsonString(satellite));
            return satellite;
        }
        return JacksonUtil.parseObject(obj.toString(), BSatellite.class);
    }

}
