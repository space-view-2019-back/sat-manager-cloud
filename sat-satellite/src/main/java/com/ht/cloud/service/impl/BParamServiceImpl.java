package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {
    @Autowired
    public IRedisService redisService;

    /**
     * 根据卫星ID 和 参数代号获取对应的信息
     */
    @Override
    public BParam getEntityByCache(Long satelliteId) {
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BPARAM_SATELLITE_ID_PARA_CODE, satelliteId);
        Object redisObj = redisService.get(redisKey);
        if (ObjectUtils.isEmpty(redisObj)) {
            BParam ety = lambdaQuery().eq(BParam::getSatelliteId, satelliteId).one();
            redisService.set(redisKey, JacksonUtil.toJsonString(redisObj));
            return ety;
        }
        return JacksonUtil.parseObject(redisObj.toString(), BParam.class);
    }

}
