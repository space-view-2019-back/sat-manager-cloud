package com.ht.cloud.lifecycle;

import com.ht.cloud.model.entity.BPackage;
import com.ht.cloud.service.IPGBPackageService;
import com.ht.cloud.service.ITDBFrameDataService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description: 初始化TDengine
 * @author: JiachengLai
 * @create: 2023-10-27
 **/

@Slf4j
@Order(2)
@Component
public class TDengineInitializer implements CommandLineRunner {

    @Autowired
    private ITDBFrameDataService tdBFrameDataService;

    @Autowired
    private ITDBPackageDataService tdBPackageDataService;

    @Override
    public void run(String... args) {
        /* 创建超级表 */
//        tdBFrameDataService.createSTable();
//        tdBPackageDataService.createSTable();
//        // 创建超级表索引
//        tdBPackageDataService.createIndex();
    }
}
