package com.ht.cloud.service.impl;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.InstructionValidateService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class InstructionValidateServiceImpl implements InstructionValidateService {

    @Autowired
    private IRedisService redisService;

    /**
     * 获取缓存最新的paramData
     *
     * @return
     */
    @Override
    public BParamData getNewParamData(Long paramId) {
        if (null != paramId) {
            // 获取最新值
            Object dbData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(paramId));
            if (ObjectUtils.isEmpty(dbData)) {
                throw new RuntimeException("获取历史值错误 ==> " + paramId);
            }
            return JacksonUtil.parseObject(dbData.toString(), BParamData.class);
        }
        return null;
    }

}
