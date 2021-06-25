package com.ht.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScans;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/

@EnableDiscoveryClient
@EnableFeignClients
@ComponentScans({
    @ComponentScan("com.ht.cloud"),
    @ComponentScan("cn.hutool.extra.spring")}
)
@SpringBootApplication
public class SatTaskApplication {
    public static void main(String[] args) {
        SpringApplication.run(SatTaskApplication.class, args);
    }
}
