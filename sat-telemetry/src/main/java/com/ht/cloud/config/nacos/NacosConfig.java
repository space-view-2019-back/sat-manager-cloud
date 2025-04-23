package com.ht.cloud.config.nacos;

import com.alibaba.cloud.nacos.NacosDiscoveryProperties;
import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.naming.NamingService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

/**
 * @program: sat-manager-cloud-dev
 * @description: Nacos 配置类，用于注册 NamingService Bean
 * @author: JiachengLai
 * @create: 2024-11-26
 **/

// @Configuration
public class NacosConfig {

    /**
     * 创建 NamingService Bean，用于服务发现
     *
     * @param nacosDiscoveryProperties Nacos 的配置属性
     * @return NamingService 实例
     * @throws Exception 如果初始化 NamingService 失败
     */
    @Bean
    public NamingService namingService(NacosDiscoveryProperties nacosDiscoveryProperties) throws Exception {
        Properties properties = new Properties();
        properties.setProperty("serverAddr", nacosDiscoveryProperties.getServerAddr());
        properties.setProperty("namespace", nacosDiscoveryProperties.getNamespace());
        return NacosFactory.createNamingService(properties);
    }
}