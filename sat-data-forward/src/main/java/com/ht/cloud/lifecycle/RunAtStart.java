package com.ht.cloud.lifecycle;


import cn.hutool.http.HttpGlobalConfig;
import com.ht.cloud.config.ForwardConfig;
import com.ht.cloud.tcp.NettyTcpServer;
import com.ht.cloud.udp.UdpClient;
import com.ht.cloud.util.CacheUtil;
import com.ht.cloud.util.HttpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private ForwardConfig forwardConfig;

    @Override
    public void run(ApplicationArguments args) {
        HttpUtil.initSystemKey();
        /* 设置 http 超时时间  */
        HttpGlobalConfig.setTimeout(2000);
        forwardConfig.getTcpConfigList().forEach(item -> {
            NettyTcpServer server = new NettyTcpServer(item);
            server.start();
            CacheUtil.getServerMap().put(item.getCatalogNumber(), server);
        });
        new UdpClient(forwardConfig.getUdpConfig()).start();
    }
}
