package com.ht.cloud.lifecycle;

import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.ht.cloud.service.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private DynamicRoutingDataSource dynamicRoutingDataSource;

    @Autowired
    private DefaultDataSourceCreator dataSourceCreator;

    @Autowired
    private IGSateliteService sateliteService;

    @Autowired
    private IBPkgService pkgService;

    @Autowired
    private IBCommandService commandService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private ISUserService userService;

    @Override
    public void run(ApplicationArguments args){
        initSateliteList();
    }

    private void initSateliteList() {

//        redisService.del(Arrays.asList(RedisGlobalConstant.STRING_SMC_AIT_SATELLITE
//                ,RedisGlobalConstant.STRING_SMC_AIT_PARAM
//                ,RedisGlobalConstant.STRING_SMC_AIT_PACKAGE
//                ,RedisGlobalConstant.STRING_SMC_AIT_GROUP_PACKAGE
//                ,RedisGlobalConstant.STRING_SMC_AIT_COMMAND
//                ));
//

//        List<SelectVO>  sateliteList =  sateliteService.getStyleBatchSateliteList();
//        log.info("初始化卫星列表");
//        List<String> satelitIdList =  ToolsUtils.filterSatIdList(ToolsUtils.getIdList(sateliteList))   ;
//        QuerySatelliteDataDTO query =  QuerySatelliteDataDTO.builder().satelliteIdList(satelitIdList).build();
//
//        log.info("初始化包列表");
//        pkgService.getPackageList(query,true);
//
//        log.info("初始化参数列表");
//        paramService.getParamList(query);
//
//        log.info("初始指令参数列表");
//        commandService.getCmdList(query);
//        log.info("初始化完成...");
    }

}
