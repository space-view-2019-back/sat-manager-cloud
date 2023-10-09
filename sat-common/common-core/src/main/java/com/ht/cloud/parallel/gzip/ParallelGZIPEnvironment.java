package com.ht.cloud.parallel.gzip;

import com.ht.cloud.utils.SystemUtil;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * @author shevek
 */
public class ParallelGZIPEnvironment {

    private static class ThreadFactoryHolder {

        private static final ThreadFactory THREAD_FACTORY = new ThreadFactory() {
            private final ThreadFactory defaultThreadFactory = Executors.defaultThreadFactory();
            private final AtomicLong counter = new AtomicLong(0);

            @Override
            public Thread newThread(@NotNull Runnable r) {
                Thread thread = defaultThreadFactory.newThread(r);
                thread.setName("parallelgzip-" + counter.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        };
    }

    @NotNull
    public static ThreadPoolExecutor newThreadPoolExecutor(@Positive int nthreads) {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(nthreads, nthreads,
                1L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<Runnable>(nthreads * 20),
                ThreadFactoryHolder.THREAD_FACTORY,
                new ThreadPoolExecutor.CallerRunsPolicy());
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    private static class ThreadPoolHolder {

        private static final ExecutorService EXECUTOR = newThreadPoolExecutor(SystemUtil.getAvailableProcessors());
    }

    @NotNull
    public static ExecutorService getSharedThreadPool() {
        return ThreadPoolHolder.EXECUTOR;
    }
}
