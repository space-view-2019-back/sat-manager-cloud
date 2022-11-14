package com.ht.cloud.util;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.tcp.NettyTcpServer;
import com.ht.cloud.thread.LogThread;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CacheUtil {

    @Getter
    /* key  卫星标识  val-日志线程 */
    private static ConcurrentHashMap<String, LogThread> logThreadMap = new ConcurrentHashMap<>();
    /**
     * tcp 缓存Map
     */
    @Getter
    private static Map<String, NettyTcpServer> serverMap = new HashMap<>();

    public static void writeLog(String logPath, String packData) {
        String lockKey = "udp-log";
        LogThread thread = logThreadMap.get(lockKey);
        if (ObjectUtil.isEmpty(thread)) {
            /*开启一个线程去监视数据*/
            thread = new LogThread(logPath);
            logThreadMap.put(lockKey, thread);
            thread.start();
        }
        thread.putLog(packData);
    }
}
