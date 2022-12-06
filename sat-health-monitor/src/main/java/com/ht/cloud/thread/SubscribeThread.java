package com.ht.cloud.thread;

import cn.hutool.core.util.ObjectUtil;
import com.googlecode.aviator.AviatorEvaluator;
import com.ht.cloud.bo.CheckSubscribe;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.CheckThreadFactory;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;


@Slf4j
@Getter
public class SubscribeThread extends Thread {

    private Object lock;

    private CheckSubscribe subscribe;

    private long updateTime;

    public SubscribeThread(Object lock, CheckSubscribe subscribe) {
        this.lock = lock;
        this.subscribe = subscribe;
        CheckThreadFactory.subscribeIdThreadMap.put(subscribe.getId(), this);
    }

    @Override
    public void run() {
        Long subscribeId = subscribe.getId();
        String exp = subscribe.getExp();
        String description = subscribe.getDescription();
        ServiceUtil.util.redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_CHECKSUBSCRIBE_SUBSCRIBEID, subscribeId.toString(), JacksonUtil.toJsonString(subscribe));
        CheckThreadFactory.subscribeIdLockMap.put(subscribeId, lock);
        log.info("规则判读线程“{}”，初始化成功...", description);
        if (ObjectUtil.isNotEmpty(subscribe.getTimeout())) {
            updateTime = System.currentTimeMillis();
            CachedThreadPoolSingleton.getInstance().execute(new SubscribeTimeThread(this));
        }
        synchronized (lock) {
            while (true) {
                try {
                    lock.wait();
                } catch (InterruptedException e) {
                    log.info("规则判读线程“{}”，已中止！", description);
                    break;
                }
                updateTime = System.currentTimeMillis();
                log.info("规则判读线程“{}”，唤醒成功！", description);
                Object executeObj = AviatorEvaluator.execute(exp);
                if (executeObj instanceof Boolean) {
                    Boolean executeResult = (Boolean) executeObj;
                    try {
                        CheckThreadFactory.onCheckHandle(subscribe, executeResult);
                    } catch (Exception e) {
                        log.error(String.format("规则判读线程“%s”，回调函数调用失败！", description), e);
                    }
                }
            }
        }
    }

}
