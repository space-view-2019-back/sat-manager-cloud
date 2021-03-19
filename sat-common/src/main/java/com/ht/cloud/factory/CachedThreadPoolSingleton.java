package com.ht.cloud.factory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * @program: sat_manager
 * @description: CachedThreadPool单例模式
 * @author: JiachengLai
 * @create: 2020-07-13
 **/

public class CachedThreadPoolSingleton {
    private CachedThreadPoolSingleton() {
    }

    // 主要是使用了 嵌套类可以访问外部类的静态属性和静态方法 的特性
    private static class Holder {
        private static ExecutorService instance = Executors.newCachedThreadPool();
    }

    public static ExecutorService getInstance() {
        return Holder.instance;
    }
}
