package com.ht.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.EnableAspectJAutoProxy;


@EnableDiscoveryClient
@EnableFeignClients
@SpringBootApplication
@EnableAspectJAutoProxy
public class SatAitApplication {
    public static void main(String[] args) {
        SpringApplication.run(SatAitApplication.class, args);
    }
}
