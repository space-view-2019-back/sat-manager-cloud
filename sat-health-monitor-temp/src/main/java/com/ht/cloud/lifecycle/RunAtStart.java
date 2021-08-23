package com.ht.cloud.lifecycle;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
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
@Order(1)
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IBParamDataService paramDataService;
    @Autowired
    private IRUserSubscribeService userParamService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IRedisService redisService;

    @Override
    public void run(ApplicationArguments args) {
        /*对应缓存写入内存*/
        ServiceUtil.util.getParamRulesCache();
        ServiceUtil.util.getParamIdParamCache();
        ServiceUtil.util.getParamRuleEtyCache();
        ServiceUtil.util.getSatelliteIdSatelliteCache();
//        this.initUserParamCache();
        /* 另启动一个线程用于数据同步 */
        new Thread(() -> {
          this.partitionBParamDataParamIdTable();
            this.synchronizeParamDataToPg();
        }).start();

    }


    /**
     * 为pg库b_param_data表创建satellite_paramid分区
     */
    public void partitionBParamDataParamIdTable() {
        List<BSatellite> satList = satelliteService.lambdaQuery().list();
        for (BSatellite sat : satList) {
            CachedThreadPoolSingleton.getInstance().execute(()->{
                List <BParam>  paramList  =  paramService.lambdaQuery().eq(BParam::getSatelliteId, sat.getId()).list();
                log.info("b_param_data {}#{} 开始分表,数量{}",sat.getCnName(),sat.getId(),paramList.size());
                paramList.forEach(param -> {
                  paramDataService.createSatelliteIdParamIdListPartitionTable(param.getSatelliteId(), param.getId());
                });
                log.info("b_param_data {}#{} 完成分表",sat.getCnName(),sat.getId());
            });
        }
    }

    /**
     * 缓存用户订阅参数及手机号
     */
    public void initUserParamCache() {
        userParamService.initUserParamCache();
    }

    /**
     * 同步ParamData从Redis缓慢入库到Pg，削峰填谷
     */
    public void synchronizeParamDataToPg() {
        final long batchSize = 10000;
        for (; ; ) {
            try {
                Long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_HEALTHMONITOR_PARAMDATA_TO_SAVE);
                if (dataSize == 0) {
                    log.info("从Redis中往PG同步数据,无数据等待中...");
                    ThreadUtil.safeSleep(5000);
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



