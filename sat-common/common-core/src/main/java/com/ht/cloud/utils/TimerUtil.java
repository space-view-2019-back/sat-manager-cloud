package com.ht.cloud.utils;

import cn.hutool.core.date.TimeInterval;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

/**
 * @program: sat-manager-cloud
 * @description: 计时器工具类
 * @author: JiachengLai
 * @create: 2023-07-30
 **/

@Slf4j
public class TimerUtil {
    public static Cache<String, TimeInterval> timerCache = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(10)).build();

    public static void begin(String label) {
        TimeInterval timer = DateUtil.timer(true);
        timer.start(label);
        timerCache.put(label, timer);
    }

    public static void finish(String label) {
        TimeInterval timer = timerCache.getIfPresent(label);
        if (timer == null) {
            return;
        }
        timerCache.invalidate(label);
        log.info("[{}]耗时：{}ms", label, DateUtil.nano2ms(timer.interval(label)));
    }
}
