package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IRedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class CacheUtil {
    @Autowired
    public IRedisService redisService;

    public static Map<Object, Object> paramMap;
    public static Map<Object, Object> logMap;

    /* 用于调用 @Autowired注入的参数 */
    public static CacheUtil cacheUtil;

    @PostConstruct
    public void init() {
        cacheUtil = this;
    }



}
