package com.ht.cloud.utils;

import cn.hutool.core.date.TimeInterval;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

/**
 * @program: sat-manager-cloud
 * @description: 计时器工具类，支持多线程环境下标签的唯一区分
 * @author: JiachengLai
 * @create: 2023-07-30
 **/
@Slf4j
public class TimerUtil {
    /**
     * 定义一个缓存对象，用于存储计时器对象。
     * 使用 Caffeine 构建缓存，设置过期时间为10分钟。
     */
    public static Cache<String, TimeInterval> timerCache = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(10)).build();


    /**
     * 生成带线程信息的标签。
     *
     * @param label 原始标签
     * @return 带线程信息的新标签
     */
    private static String generateThreadSpecificLabel(String label) {
        return label + "-" + Thread.currentThread().getId();
    }

    /**
     * 开始计时器，用于记录代码执行时间。在多线程环境下，每个线程的计时是独立的。
     *
     * @param label 标签，用于标识计时器
     */
    public static void begin(String label) {
        String threadSpecificLabel = generateThreadSpecificLabel(label);
        TimeInterval timer = DateUtil.timer(true);
        timer.start(threadSpecificLabel);
        timerCache.put(threadSpecificLabel, timer);
    }

    /**
     * 结束计时器，并打印耗时信息。在多线程环境下，每个线程的计时是独立的。
     *
     * @param label 标签，用于找到对应的计时器
     */
    public static void finish(String label) {
        String threadSpecificLabel = generateThreadSpecificLabel(label);
        TimeInterval timer = timerCache.getIfPresent(threadSpecificLabel);
        if (timer == null) {
            return;
        }
        timerCache.invalidate(threadSpecificLabel);
        log.info("[{}]耗时：{}ms", label, DateUtil.nano2ms(timer.interval(threadSpecificLabel)));
    }

    /**
     * 根据标签自动开始或结束计时。如果是第一次调用，开始计时；如果是第二次调用，结束计时并输出耗时。在多线程环境下，保证每个线程的计时是独立的。
     *
     * @param label 标签，用于标识计时器
     */
    public static void timer(String label) {
        String threadSpecificLabel = generateThreadSpecificLabel(label);
        TimeInterval timer = timerCache.getIfPresent(threadSpecificLabel);
        if (timer == null) {
            begin(label);
        } else {
            finish(label);
        }
    }

}
