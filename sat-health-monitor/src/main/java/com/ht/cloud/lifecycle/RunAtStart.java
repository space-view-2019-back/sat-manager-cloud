package com.ht.cloud.lifecycle;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRUserParamService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
@Order(2)
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBParamDataService paramDataService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IRUserParamService userParamService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("run# {}",this.getClass().getName());
        CacheUtil.initSatelliteIdSatelliteJsonMap();
        CacheUtil.initParamIdParamJsonMap();
        CacheUtil.initParamIdRuleJsonsMap();
        CacheUtil.initRuleIdRuleJsonsMap();
        this.initUserParamCache();
        this.synchronizeParamDataToPg();
        // this.partitionBParamDataTable();
        // this.partitionBPrameDataParamIdTable();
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
    public void partitionBPrameDataParamIdTable() {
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

    public void synchronizeParamDataToPg() {
        final long batchSize = 10000;
        for (; ; ) {
            try {
                Long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE);
                if (dataSize == 0) {
                    log.info("从Redis中往PG同步数据,无数据等待中...");
                    ThreadUtil.safeSleep(1000);
                    continue;
                }
                Long operateSize;
                if (dataSize > batchSize) {
                    operateSize = batchSize;
                } else {
                    operateSize = dataSize;
                }
                List<Object> paramDataJsons = redisService.lRange(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE, 0, operateSize - 1);

                List<BParamData> paramDataList = paramDataJsons.stream().map(e -> JacksonUtil.parseObject(e.toString(), BParamData.class)).collect(Collectors.toList());
                this.paramDataService.saveBatch(paramDataList);

                redisService.ltrim(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE, operateSize);
                log.info("从Redis中往PG同步数据，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("从Redis中往PG同步数据异常！", e);
            }
        }
    }
}



