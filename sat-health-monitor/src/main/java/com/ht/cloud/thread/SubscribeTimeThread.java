package com.ht.cloud.thread;

import cn.hutool.core.thread.ThreadUtil;
import com.ht.cloud.factory.CheckThreadFactory;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SubscribeTimeThread extends Thread{

    private SubscribeThread subscribeThread;

    public SubscribeTimeThread( SubscribeThread subscribeThread) {
        this.subscribeThread = subscribeThread;
        CheckThreadFactory.subscribeTimeThreadMap.put(subscribeThread.getSubscribe().getId(),this);
    }

    @Override
    public void run() {
        log.info("订阅计时线程“{}”，初始化成功...", subscribeThread.getSubscribe().getDescription());
        long timeoutMillis = subscribeThread.getSubscribe().getTimeout()*1000,
                subMillis = 0;
        /* 判断是否超时 */
        while (subMillis < timeoutMillis) {
            subMillis = System.currentTimeMillis() - subscribeThread.getUpdateTime();
            ThreadUtil.safeSleep(100);
        }
        log.info("计时线程“{}”,超时调用失败逻辑", subscribeThread.getSubscribe().getDescription());
        /* 先回调处理失败，然后再取消订阅 */
        CheckThreadFactory.onCheckHandle(subscribeThread.getSubscribe(), false);
        ServiceUtil.util.getCheckController().cancelSubscribe(subscribeThread.getSubscribe().getId());
    }

}
