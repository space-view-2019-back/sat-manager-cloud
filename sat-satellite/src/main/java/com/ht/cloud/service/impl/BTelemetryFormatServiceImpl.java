package com.ht.cloud.service.impl;

import cn.hutool.core.thread.ThreadUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTelemetryFormatMapper;
import com.ht.cloud.entity.BTelemetryFormat;
import com.ht.cloud.service.IBTelemetryFormatService;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-07
 */
@Service
public class BTelemetryFormatServiceImpl extends ServiceImpl<BTelemetryFormatMapper, BTelemetryFormat> implements IBTelemetryFormatService {
    public static void main(String[] args) throws Exception {
        TestThread running = new TestThread();
        running.run();
        ThreadUtil.safeSleep(1000);
        running.wait();
//        System.out.println("Thread Stop");
//        ThreadUtil.safeSleep(3000);
//        running.notify();
//        System.out.println("Thread Notify");
//        ThreadUtil.safeSleep(3000);
//        running.interrupt();
//        System.out.println("Thread end");
//        ThreadUtil.safeSleep(3000);
//        running.notify();
    }

    static class TestThread implements Runnable {
        @Override
        public void run() {
            while (true) {
                System.out.println("running");
            }
        }
    }

}
