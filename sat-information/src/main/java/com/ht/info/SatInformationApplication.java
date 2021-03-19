package com.ht.info;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.ht.info.dao.mapper")
public class SatInformationApplication {
    public static void main(String[] args) {
        SpringApplication.run(SatInformationApplication.class, args);
    }
}
