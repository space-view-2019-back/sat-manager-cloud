package com.ht.cloud.config;

import org.apache.rocketmq.spring.autoconfigure.RocketMQAutoConfiguration;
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

}