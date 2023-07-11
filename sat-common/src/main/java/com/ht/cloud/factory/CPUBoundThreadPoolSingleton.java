package com.ht.cloud.factory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * @program: sat_manager_cloud
 * @description: CPU密集型自定义线程池枚举单例，（线程数=逻辑核心数N+1）
 * @author: JiachengLai
 * @create: 2022-07-14
 **/

public class CPUBoundThreadPoolSingleton {
    private CPUBoundThreadPoolSingleton() {
    }

    private enum SingletonEnum {
        /**
         * 实例
         */
        INSTANCE;

        private final ExecutorService instance;

        SingletonEnum() {
            /* 获取逻辑核心数 */
            final int cpuCoreNum = Runtime.getRuntime().availableProcessors();
            final int poolSize = cpuCoreNum + 1;
            /* 构建线程池 */
            instance = new ThreadPoolExecutor(
                    poolSize,
                    poolSize,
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
