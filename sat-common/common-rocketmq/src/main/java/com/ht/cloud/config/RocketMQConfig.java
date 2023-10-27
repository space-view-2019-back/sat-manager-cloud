package com.ht.cloud.config;

import org.apache.rocketmq.spring.autoconfigure.RocketMQAutoConfiguration;
import org.apache.rocketmq.tools.admin.DefaultMQAdminExt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * @program: sat-manager-cloud
 * @description: Springboot-3.0已经放弃了spring.plants自动装配，它被/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports所取代，添加这个文件是为了兼容。
 * @author: JiachengLai
 * @create: 2023-09-16
 **/

@Configuration
@Import({RocketMQAutoConfiguration.class})
public class RocketMQConfig {

    @Value("${rocketmq.name-server}")
    private String namesrvAddr;

    /**
     * 创建DefaultMQAdminExt对象并进行初始化
     *
     * @return 已初始化的DefaultMQAdminExt对象
     */
    @Bean(initMethod = "start", destroyMethod = "shutdown")
    public DefaultMQAdminExt defaultMQAdminExt() {
        DefaultMQAdminExt mqAdminExt = new DefaultMQAdminExt();
        mqAdminExt.setNamesrvAddr(namesrvAddr);
        return mqAdminExt;
    }
}