package com.ht.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/

@EnableDiscoveryClient
@SpringBootApplication
public class SatDataMigrateApplication {
    public static void main(String[] args) {
        SpringApplication.run(SatDataMigrateApplication.class, args);
    }
}
