package com.ht.cloud;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/


@EnableDiscoveryClient
@EnableFeignClients
@SpringBootApplication
@MapperScan("com.ht.cloud.dao.mapper")
public class SatSatelliteApplication {
    public static void main(String[] args) {
        SpringApplication.run(SatSatelliteApplication.class, args);
    }
}
