package com.ht.cloud.utils;


import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.CheckController;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.*;
import lombok.Getter;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service与数据缓存
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

@Component
@Getter
public class ServiceUtil {
    /* 用于调用 @Autowired注入的参数 */
    public static ServiceUtil util;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IBParamService paramService;

    @Autowired
    public IBParamDataService paramDataService;

    @Autowired
    public RocketMQTemplate rocketMQTemplate;

    @Autowired
    public IDEnumerateService enumerateService;

    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    public IBCustomizedParamService customizedParamService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public CheckController checkController;

    @Autowired
    public ICustomRedisService customRedisService;

    private static Map<Long, BParam> paramIdBParamMap;


    private volatile Map<Object, Object> paramRuleEtyMap;

    private volatile Map<Object, Object> satelliteMap;

    private volatile Map<Object, Object> paramRulesMap;

    @PostConstruct
    public void init() {
        util = this;
    }

    /**
     * 根据参数id获取参数
     */
    public static BParam getBParam(Long paramId) {
        return JacksonUtil.parseObject(ServiceUtil.util.getRedisService().hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,paramId.toString())
                , BParam.class);
    }


    /**
     * 根据参数id获取参数
     */
    public static BParam getBParam(BParamData paramData) {
        return getBParam(paramData.getParamId());
    }

    public static ICustomRedisService getCustomRedisService() {
        return ServiceUtil.util.customRedisService;
    }
}
