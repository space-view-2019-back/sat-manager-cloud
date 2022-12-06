package com.ht.cloud.lifecycle;

import cn.hutool.core.util.ClassUtil;
import com.googlecode.aviator.AviatorEvaluator;
import com.ht.cloud.config.function.GeFunction;
import com.ht.cloud.config.function.base.BaseFunction;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BWatchRule;
import com.ht.cloud.enums.WatchTypeEnum;
import com.ht.cloud.service.IBWatchRuleService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
@Order(1)
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IRUserSubscribeService userParamService;

    @Autowired
    private IBWatchRuleService watchRuleService;

    @Autowired
    private IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {

        /*对应缓存写入内存*/
        CacheUtil.initParamIdParamJsonMap();
        CacheUtil.initSatelliteIdSatelliteJsonMap();

        this.initUserParamCache();
        initParamWatchRule();
        initFunction();
    }

    private void initFunction() {
        String packagePath= "com.ht.cloud.config.function";
        ClassUtil.scanPackage(packagePath).stream().filter(item->!item.getName().contains("base")).forEach(pck->{
            Class<BaseFunction> functionClass = ClassUtil.loadClass(pck.getName(),true);
            try {
                AviatorEvaluator.addFunction(functionClass.newInstance());
                log.info("加载解析器 {} 成功：",functionClass.getName());
            } catch (Exception e) {
                log.error("加载失败："+functionClass.getName(),e);
            }
        });
    }

    private void initParamWatchRule() {
        watchRuleService.initParamWatchRule();
    }

    /**
     * 缓存用户订阅参数及手机号
     */
    public void initUserParamCache() {
        userParamService.initUserParamCache();
    }
}



