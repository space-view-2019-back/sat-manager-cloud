package com.ht.cloud.factory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * @program: sat_manager_cloud
 * @description: 健康判读钉钉/用户消息发送线程
 * @author: JiachengLai
 * @create: 2022-07-14
 **/

public class HealthCheckMessageThreadPoolSingleton {
    private HealthCheckMessageThreadPoolSingleton() {
    }

    private enum SingletonEnum {
        /**
         * 实例
         */
        INSTANCE;

        private final ExecutorService instance;

        SingletonEnum() {
            /* 构建线程池 */
            instance = new ThreadPoolExecutor(
                    1,
                    1,
                    0L,
                    TimeUnit.MILLISECONDS,
                    new LinkedBlockingQueue<>());
        }

        private ExecutorService getInstance() {
            return instance;
        }
    }

    public static ExecutorService getInstance() {
        return SingletonEnum.INSTANCE.getInstance();
    }
}
