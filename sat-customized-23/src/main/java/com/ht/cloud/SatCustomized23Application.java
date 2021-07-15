package com.ht.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/


@EnableDiscoveryClient
@EnableFeignClients
@SpringBootApplication
public class SatCustomized23Application {
    public static void main(String[] args) {
        SpringApplication.run(SatCustomized23Application.class, args);
    }
}
