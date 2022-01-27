package com.ht.cloud.lifecycle;

import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
@Order(1)
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBParamDataService paramDataService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IRUserSubscribeService userParamService;
    @Autowired
    private IBParamService paramService;

    @Override
    public void run(ApplicationArguments args) {
        /*对应缓存写入内存*/
        ServiceUtil.util.getParamRulesCache();
        ServiceUtil.util.getParamIdParamCache();
        ServiceUtil.util.getParamRuleEtyCache();
        ServiceUtil.util.getSatelliteIdSatelliteCache();
        this.initUserParamCache();
        // this.partitionBParamDataTable();
        // this.partitionBParamDataParamIdTable();
        // log.info("分区完成！");
    }


    /**
     * 为pg库b_param_data表创建分区
     */
    public void partitionBParamDataTable() {
        satelliteService.list().forEach(sat -> {
            paramDataService.createSatelliteIdListPartitionTable(sat.getId());
        });
    }

    /**
     * 为pg库b_param_data表创建satellite_paramid分区
     */
    public void partitionBParamDataParamIdTable() {
        paramService.list().forEach(param -> {
            paramDataService.createSatelliteIdParamIdListPartitionTable(param.getSatelliteId(), param.getId());
        });
    }

    /**
     * 缓存用户订阅参数及手机号
     */
    public void initUserParamCache() {
        userParamService.initUserParamCache();
    }
}



