package com.ht.cloud.config;

import com.baomidou.dynamic.datasource.processor.DsProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AitDynamicDataSourceConfig {

    @Bean
    public DsProcessor dsProcessor() {
        return new AitDsProcessor();
    }
}