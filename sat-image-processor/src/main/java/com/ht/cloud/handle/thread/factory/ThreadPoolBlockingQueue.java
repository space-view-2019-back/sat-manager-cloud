package com.ht.cloud.handle.thread.factory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;



public class ThreadPoolBlockingQueue {
    
    private ThreadPoolBlockingQueue() {
        
    }
    // 主要是使用了 嵌套类可以访问外部类的静态属性和静态方法 的特性
    private static class Holder {
        private static ThreadPoolExecutor instance =new ThreadPoolExecutor(5, 5,
            0L, TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<Runnable>());
    }

    public static ExecutorService getInstance() {
        return Holder.instance;
    }
}
