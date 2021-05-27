package com.ht.cloud.websocket.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

/**
 * @program: SatManager
 * @description: WebSocket配置类
 * @author: JiachengLai
 * @create: 2019-12-26
 **/
@Configuration
public class WebSocketConfig {
    @Bean
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }

    @Bean
    public SatEndpointConfigure newConfigure() {
        return new SatEndpointConfigure();
    }
}
