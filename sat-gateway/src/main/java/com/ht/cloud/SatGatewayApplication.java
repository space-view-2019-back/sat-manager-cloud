package com.ht.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-14
 **/

@SpringBootApplication
@EnableDiscoveryClient
public class SatGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(SatGatewayApplication.class, args);
    }
}
