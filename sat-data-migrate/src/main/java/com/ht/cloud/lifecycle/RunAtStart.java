package com.ht.cloud.lifecycle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IPGBParamDataService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ITDBParamDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Slf4j
@Component
@Order(1)
@Profile("!testMode")
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private IPGBParamDataService pgParamDataService;

    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Override
    public void run(ApplicationArguments args) {
        /* Redis—PG同步服务 */
        new Thread(this::syncParamDataToPg).start();
        /* Redis—TD同步服务 */
        new Thread(this::syncParamDataToTd).start();
    }

    /**
     * 遥测参数Redis—PG同步服务
     */
    public void syncParamDataToPg() {
        final long batchSize = 10000;
        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_PG);
                if (dataSize == 0) {
                    log.info("Redis—PG同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }

                long operateSize = Math.min(dataSize, batchSize);
                List<Object> paramDataJsons = redisService.lRange(
                        RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_PG
                        , 0, operateSize - 1
                );

                List<BParamData> paramDataList = paramDataJsons.stream()
                        .map(e -> JacksonUtil.parseObject(e.toString(), BParamData.class))
                        .collect(Collectors.toList());
                this.pgParamDataService.saveBatch(paramDataList);

                redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_PG, operateSize);
                log.info("Redis—PG同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("Redis—PG同步服务：数据同步异常！", e);
            }
        }
    }

    /**
     * 遥测参数Redis—TD同步服务
     */
    public void syncParamDataToTd() {
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(10);
        final long batchSize = 50000;
        final int singleThreadSize = 5000;
        TimeInterval timer = DateUtil.timer();
        AtomicBoolean isSaveSuccess = new AtomicBoolean();

        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_TD);
                if (dataSize == 0) {
                    log.info("Redis—TD同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }
                long operateSize = Math.min(dataSize, batchSize);
                List<Object> paramDataJsons = redisService.lRange(
                        RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_TD
                        , 0, operateSize - 1
                );

                List<BParamData> paramDataList = paramDataJsons.stream()
                        .map(e -> JacksonUtil.parseObject(e.toString(), BParamData.class))
                        .collect(Collectors.toList());

                List<List<BParamData>> splitDataList = CollectionUtil.split(paramDataList, singleThreadSize);
                int splitDataListLen = splitDataList.size();
                timer.restart();
                CountDownLatch countDownLatch = new CountDownLatch(splitDataListLen);
                isSaveSuccess.set(true);
                for (List<BParamData> dataToSave : splitDataList) {
                    fixedThreadPool.execute(() -> {
                        try {
                            this.tdParamDataService.saveBatch(dataToSave);
                        } catch (UncategorizedSQLException e) {
                            log.error("Redis—TD同步服务：数据批量入库异常！存在参数未分区！");
                            String cause = e.getCause().getMessage();
                            /* 如果表不存在则自动建表 */
                            if (cause.contains("Table does not exist")) {
                                // 根据卫星建立超级表
                                this.tdParamDataService.partition(dataToSave);
                            }
                            isSaveSuccess.set(false);
                        } catch (Exception e) {
                            isSaveSuccess.set(false);
                            log.error("Redis—TD同步服务：数据批量入库异常！", e);
                        }
                        countDownLatch.countDown();
                    });
                }
                countDownLatch.await();
                log.info("Redis—TD同步服务：每万条同步耗时{}ms", timer.intervalMs() / (batchSize / 10000));

                if (isSaveSuccess.get()) {
                    redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_TD, operateSize);
                } else {
                    log.error("Redis—TD同步服务：数据同步失败，数据保留在Redis中");
                }
                log.info("Redis—TD同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("Redis—TD同步服务：数据同步异常！", e);
            }
        }
    }
}