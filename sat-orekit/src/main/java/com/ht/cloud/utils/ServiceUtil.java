package com.ht.cloud.utils;

import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTleService;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @program: sat-manager-cloud
 * @description: 用于调用Service层工具类
 * @author: JiachengLai
 * @create: 2022-09-08
 **/
@Data
@Component
public class ServiceUtil {

    public static ServiceUtil util;

    @Autowired
    public IBSatelliteService satelliteService;

    @Autowired
    public IBTleService tleService;

    @PostConstruct
    public void init() {
        util = this;
    }
}
