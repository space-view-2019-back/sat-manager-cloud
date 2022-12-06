package com.ht.cloud.factory;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.expression.ExpressionUtil;
import com.googlecode.aviator.AviatorEvaluator;
import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.thread.SubscribeThread;
import com.ht.cloud.utils.HttpUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @program: sat-manager-cloud
 * @description: 规则判读线程工厂
 * @author: JiachengLai
 * @create: 2022-05-20
 **/

@Slf4j
public class CheckThreadFactory {

    /* key-subscribeId value-线程 */
    public static Map<Long, Thread> subscribeIdThreadMap = new ConcurrentHashMap<>();

    /* key-subscribeId value-Lock对象 */
    public static Map<Long, Object> subscribeIdLockMap = new ConcurrentHashMap<>();

    /* key-subscribeId value-计时线程 */
    public static Map<Long, Thread> subscribeTimeThreadMap = new ConcurrentHashMap<>();

    static {
        /* 用于Redis正常，项目重启时恢复 订阅数据及订阅线程 */
        Map<Object, Object> subscribeIdSubscribeJsonMap = ServiceUtil.util.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID);
        subscribeIdSubscribeJsonMap.forEach((key, value) -> {
            CheckSubscribe subscribe = getCheckSubscribe(Long.valueOf(key.toString()));
            if (ObjectUtil.isNotNull(subscribe)) {
                log.info("检测到服务重启，已从Redis中恢复规则订阅“{}”", subscribe.getDescription());
                makeCheckThread(subscribe);
            }
        });
    }

    /**
     * 创建订阅规则判读线程
     */
    public static void makeCheckThread(CheckSubscribe subscribe) {
        CachedThreadPoolSingleton.getInstance().execute(new SubscribeThread(new Object(),subscribe));
    }

    /**
     * 触发订阅规则判读线程
     */
    public static void triggerCheckThread(Long subscribeId) {
        CheckSubscribe subscribe = getCheckSubscribe(subscribeId);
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
        CheckSubscribe subscribe = getCheckSubscribe(subscribeId);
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
        /* 计时线程销毁 */
        Thread subscribeTimeThread = subscribeTimeThreadMap.get(subscribeId);
        if(ObjectUtil.isNotEmpty(subscribeTimeThread)){
            checkThread.interrupt();
            subscribeTimeThreadMap.remove(subscribeId);
        }
        /* 从Redis中移除订阅规则记录 */
        ServiceUtil.util.redisService.hDel(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID, subscribeId.toString());
        /* 打印日志 */
        log.info("规则判读线程“{}”，判读中止，订阅已取消！", subscribe.getDescription());
    }

    /**
     * 触发判读的回调函数
     */
    public static void onCheckHandle(CheckSubscribe subscribe,Boolean isSuccess) {
        CheckSubscribe.Callback callback = isSuccess ? subscribe.getSuccessCallback():subscribe.getFailCallback();
        if(ObjectUtil.isNotEmpty(callback)){
            log.info("规则判读线程“{}”，判读成功，触发callback！", subscribe.getDescription());
            String backendUrl = ServiceUtil.util.enumerateService.getByLabel("BACKEND_URL").getValue() + callback.getUrl();
            String callbackParam = callback.getParam();
            Object response = null;
            switch (callback.getType()) {
                case FORM:
                    response = HttpUtil.requestByGateway(HttpUtil.RequestType.POST_FORM, backendUrl, callbackParam, null);
                    break;
                case JSON:
                    response = HttpUtil.requestByGateway(HttpUtil.RequestType.POST_JSON, backendUrl, callbackParam, null);
                    break;
                default:
                    // do nothing
            }
            log.info("规则判读线程“{}”，callback触发成功！返回内容:{}", subscribe.getDescription(), JacksonUtil.toJsonString(response));
        }
      }

    /**
     * 获取CheckSubscribe对象
     */
    public static CheckSubscribe getCheckSubscribe(Long subscribeId) {
        Object subscribeObj = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID, subscribeId.toString());

        if (ObjectUtil.isNull(subscribeObj)) {
            return null;
        }

        return JacksonUtil.parseObject(subscribeObj.toString(), CheckSubscribe.class);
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
            ServiceUtil.util.redisService.sAdd(String.format(RedisGlobalConstant.SET_SMC_HEALTHMONITOR_CHECKPARAM_SUBSCRIBEID, paramId), subscribeId.toString());
        });
    }

    /**
     * 销毁参数与判读订阅之间的联系
     */
    public static void destroyParamSubscribeConnection(CheckSubscribe checkSubscribe) {
        /* 获取表达式中的所有参数id */
        List<String> paramIds = RegexUtil.getSnowflakeIds(checkSubscribe.getExp());

        /* 解除参数与判读订阅的关联 */
        paramIds.forEach(paramId -> cancelParamSubscribeConnection(paramId, checkSubscribe.getId().toString()));
    }

    /**
     * 取消参数与判读订阅之间的联系
     */
    public static void cancelParamSubscribeConnection(String paramId, String subscribeId) {
        ServiceUtil.util.redisService.sRemove(String.format(RedisGlobalConstant.SET_SMC_HEALTHMONITOR_CHECKPARAM_SUBSCRIBEID, paramId), subscribeId);
    }
}
