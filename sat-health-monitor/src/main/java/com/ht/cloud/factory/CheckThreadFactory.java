package com.ht.cloud.factory;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.expression.ExpressionUtil;
import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 规则判读线程工厂
 * @author: JiachengLai
 * @create: 2022-05-20
 **/

@Slf4j
public class CheckThreadFactory {

    /* key-subscribeId value-线程 */
    public static Map<Long, Thread> subscribeIdThreadMap = new HashMap<>();

    /* key-subscribeId value-CheckSubscribe对象 */
    public static Map<Long, CheckSubscribe> subscribeIdSubscribeMap = new HashMap<>();

    /* key-subscribeId value-Lock对象 */
    public static Map<Long, Object> subscribeIdLockMap = new HashMap<>();

    /**
     * 创建订阅规则判读线程
     */
    public static void makeCheckThread(CheckSubscribe subscribe) {
        Long subscribeId = subscribe.getId();
        subscribeIdSubscribeMap.put(subscribeId, subscribe);
        String exp = subscribe.getExp();
        String description = subscribe.getDescription();
        List<String> paramIds = RegexUtil.getSnowflakeIds(exp);

        /* 创建lock */
        Object lock = new Object();
        subscribeIdLockMap.put(subscribeId, lock);

        Thread checkThread = new Thread(() -> {
            log.info("规则判读线程“{}”，初始化成功...", description);

            synchronized (lock) {
                while (true) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        log.info("规则判读线程“{}”，已中止！", description);
                        break;
                    }
                    log.info("规则判读线程“{}”，唤醒成功！", description);
                    boolean isReady = true;
                    String calcExp = exp;
                    for (String paramId : paramIds) {
                        Object paramDataObj = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId);
                        if (ObjectUtil.isNull(paramDataObj)) {
                            log.info("判读规则“{}”跳过判读，原因:参数{}无历史值...", description, paramId);
                            isReady = false;
                            break;
                        }
                        Double paramValue = JacksonUtil.parseObject(paramDataObj.toString(), BParamData.class).getParamValue();

                        calcExp = calcExp.replaceAll(paramId, paramValue.toString());
                    }

                    if (isReady) {
                        boolean eval = Boolean.parseBoolean(ExpressionUtil.eval(calcExp, Dict.create()).toString());
                        if (eval == subscribe.getExpectedResult()) {
                            log.info("规则判读线程“{}”，判读成功！已调用回调函数！", description);
                            CheckThreadFactory.onCheckSuccess(subscribe);
                        } else {
                            log.info("规则判读线程“{}”，判读失败！", description);
                        }
                    } else {
                        log.info("规则判读线程“{}”，参数缓存未就绪，跳过判读...", description);
                    }
                }
            }
        });
        checkThread.start();
        subscribeIdThreadMap.put(subscribeId, checkThread);
    }

    /**
     * 触发订阅规则判读线程
     */
    public static void triggerCheckThread(Long subscribeId) {
        CheckSubscribe subscribe = subscribeIdSubscribeMap.get(subscribeId);
        /* 启动判读线程 */
        Object lock = subscribeIdLockMap.get(subscribeId);
        synchronized (lock) {
            log.info("规则判读线程“{}”，触发唤醒！", subscribe.getDescription());
            lock.notify();
        }
    }

    /**
     * 销毁订阅规则判读线程
     */
    public static void destroyCheckThread(Long subscribeId) {
        CheckSubscribe subscribe = subscribeIdSubscribeMap.get(subscribeId);
        if (ObjectUtil.isNull(subscribe)) {
            return;
        }
        /* 中止判读线程 */
        Thread checkThread = subscribeIdThreadMap.get(subscribeId);
        checkThread.interrupt();
        /* 移除这个线程记录 */
        subscribeIdThreadMap.remove(subscribeId);
        /* 删除锁 */
        subscribeIdLockMap.remove(subscribeId);
        /* 删除订阅规则记录 */
        subscribeIdSubscribeMap.remove(subscribeId);

        /* 打印日志 */
        log.info("规则判读线程“{}”，判读中止，订阅已取消！", subscribe.getDescription());
    }

    /**
     * 触发判读成功的回调函数
     */
    public static void onCheckSuccess(CheckSubscribe subscribe) {
        log.info("规则判读线程“{}”，判读成功，触发callback！", subscribe.getDescription());
        final String token = "qxsjAdmin@2021";
        String backendUrl = ServiceUtil.util.enumerateService.getByLabel("BACKEND_URL").getValue() + subscribe.getCallbackUrl();
        String callbackParam = subscribe.getCallbackParam();
        String response = "";

        switch (subscribe.getCallbackType()) {
            case FORM:
                response = HttpRequest
                        .post(backendUrl)
                        .header("Authorization", token)
                        .form((HashMap<String, Object>) JacksonUtil.parseObject(callbackParam, HashMap.class))
                        .execute()
                        .body();
                break;
            case JSON:
                response = HttpRequest
                        .post(backendUrl)
                        .header("Authorization", token)
                        .header(Header.CONTENT_TYPE, "application/json; charset=UTF-8")
                        .body(callbackParam)
                        .execute()
                        .body();
                break;
            default:
                // do nothing
        }
        log.info("规则判读线程“{}”，callback触发成功！返回内容:{}", subscribe.getDescription(), response);
    }

    /**
     * 获取CheckSubscribe对象
     */
    public static CheckSubscribe getCheckSubscribe(Long subscribeId) {
        return subscribeIdSubscribeMap.get(subscribeId);
    }

    /**
     * 建立参数与判读订阅之间的联系
     */
    public static void buildParamSubscribeConnection(CheckSubscribe checkSubscribe) {
        Long subscribeId = checkSubscribe.getId();

        /* 获取表达式中的所有参数id */
        List<String> paramIds = RegexUtil.getSnowflakeIds(checkSubscribe.getExp());

        /* 建立参数与判读订阅的关联 */
        paramIds.forEach(paramId -> {
            ServiceUtil.util.redisService.sAdd(String.format(RedisGlobalConstant.SET_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID, paramId), subscribeId.toString());
        });
    }

    /**
     * 销毁参数与判读订阅之间的联系
     */
    public static void destroyParamSubscribeConnection(CheckSubscribe checkSubscribe) {
        /* 获取表达式中的所有参数id */
        List<String> paramIds = RegexUtil.getSnowflakeIds(checkSubscribe.getExp());

        /* 建立参数与判读订阅的关联 */
        paramIds.forEach(paramId -> {
            cancelParamSubscribeConnection(paramId, checkSubscribe.getId().toString());
        });
    }

    /**
     * 取消参数与判读订阅之间的联系
     */
    public static void cancelParamSubscribeConnection(String paramId, String subscribeId) {
        ServiceUtil.util.redisService.sRemove(String.format(RedisGlobalConstant.SET_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID, paramId), subscribeId);
    }
}
