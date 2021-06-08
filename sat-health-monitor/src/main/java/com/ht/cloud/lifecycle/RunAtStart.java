package com.ht.cloud.lifecycle;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
@Component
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
        this.partitionBParamDataTable();
        // this.partitionBPrameDataParamIdTable();
        CacheUtil.initSatelliteIdSatelliteJsonMap();
        CacheUtil.initParamIdParamJsonMap();
        CacheUtil.initParamIdRuleJsonsMap();
        this.initUserParamCache();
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

    @Scheduled(fixedDelay = 500)
    public void synchronizeParamDataToPg() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            Long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE);
            if (dataSize == 0) {
                return;
            }
            Long operateSize;
            if (dataSize > 10000) {
                operateSize = 10000L;
            } else {
                operateSize = dataSize;
            }
            List<Object> paramDataJsons = redisService.lRange(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE, 0, operateSize - 1);
            redisService.ltrim(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE, operateSize);

            List<BParamData> paramDataList = paramDataJsons.stream().map(e -> JacksonUtil.parseObject(e.toString(), BParamData.class)).collect(Collectors.toList());
            this.paramDataService.saveBatch(paramDataList);
            log.info("从Redis中往PG同步数据，同步数{},余量{}", operateSize, dataSize);
        });
    }
}



