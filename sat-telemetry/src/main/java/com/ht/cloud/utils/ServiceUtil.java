package com.ht.cloud.utils;

import com.ht.cloud.bo.ParamCacheData;
import com.ht.cloud.service.*;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Component
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil serviceUtil;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public ICustomRedisService customRedisService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IRocketMQService rocketMQService;

    @Autowired
    public ITDBFrameDataService tdFrameDataService;

    @Autowired
    public IBTleService tleService;

    public static Map<String, ParamCacheData> paramCacheDataMap = new HashMap<>();

    @PostConstruct
    public void init() {
        serviceUtil = this;
    }

    public static ICustomRedisService getCustomRedisService() {
        return ServiceUtil.serviceUtil.customRedisService;
    }


    public static ParamCacheData getParamCacheData(Long paramId,  String rawValue, Boolean delayFlag) {
        return paramCacheDataMap.get(getCacheKey(paramId, rawValue, delayFlag));
    }

    public static ParamCacheData putParamCacheData(Long paramId,  String rawValue, Boolean delayFlag,Double paramValue,String paramValueDetail,Double rawValueDetail) {
        return paramCacheDataMap.put(getCacheKey(paramId, rawValue, delayFlag),ParamCacheData.builder().rawValue(rawValue).paramValue(paramValue).paramValueDetail(paramValueDetail).build() );
    }

    public static String getCacheKey(Long paramId,  String rawValue, Boolean delayFlag) {
        return String.format("%s_%s_%s",paramId,rawValue,delayFlag);
    }

}
