package com.sat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@ConfigurationPropertiesScan("com.sat.properties")
@EnableConfigurationProperties
@EnableScheduling
@SpringBootApplication
public class SatDataMonitor23Application {
	 
	public static void main(String[] args) {
		SpringApplication.run(SatDataMonitor23Application.class, args);
	}
	
}
