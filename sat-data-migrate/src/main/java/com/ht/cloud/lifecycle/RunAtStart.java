package com.ht.cloud.lifecycle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private ITDBPackageDataService tdPackageDataService;

    @Autowired
    private ITDBParamDataService tdParamDataService;

    @Autowired
    private IPGBPackageDataService pgPackageDataService;

    @Override
    public void run(ApplicationArguments args) {
        /* [遥测包]Redis—>PG同步服务 */
        new Thread(this::syncPackageDataToPg).start();
        /* [遥测参数]Redis—>PG同步服务 */
        new Thread(this::syncParamDataToPg).start();
        /* [遥测帧]Redis—>TD同步服务 */
        new Thread(this::syncFrameDataToTd).start();
        /* [遥测包]Redis—>TD同步服务 */
        new Thread(this::syncPackageDataToTd).start();
        /* [遥测参数]Redis—>TD同步服务 */
        new Thread(this::syncParamDataToTd).start();
    }

    /**
     * 遥测参数[遥测参数]Redis—>PG同步服务
     */
    public void syncParamDataToPg() {
        final long batchSize = 10000;
        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PARAMDATA);
                if (dataSize == 0) {
                    log.info("[遥测参数]Redis—>PG同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }

                long operateSize = Math.min(dataSize, batchSize);
                List<Object> paramDataJsons = redisService.lRange(
                        RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PARAMDATA
                        , 0, operateSize - 1
                );

                List<BParamData> paramDataList = paramDataJsons.stream()
                        .map(e -> JacksonUtil.parseObject(e.toString(), BParamData.class))
                        .collect(Collectors.toList());
                this.pgParamDataService.saveBatch(paramDataList);

                redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PARAMDATA, operateSize);
                log.info("[遥测参数]Redis—>PG同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("[遥测参数]Redis—>PG同步服务：数据同步异常！", e);
            }
        }
    }

    /**
     * [遥测包]Redis—>PG同步服务
     */
    public void syncPackageDataToPg() {
        final long batchSize = 10000;
        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA);
                if (dataSize == 0) {
                    log.info("[遥测包]Redis—>PG同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }
                long operateSize = Math.min(dataSize, batchSize);
                List<Object> paramDataJsons = redisService.lRange(
                        RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA
                        , 0, operateSize - 1
                );
                List<BPackageData> paramDataList = paramDataJsons.stream()
                        .map(e -> JacksonUtil.parseObject(e.toString(), BPackageData.class))
                        .collect(Collectors.toList());
                this.pgPackageDataService.saveBatch(paramDataList);
                redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA, operateSize);
                log.info("[遥测包]Redis—>PG同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("[遥测包]Redis—>PG同步服务：数据同步异常！", e);
            }
        }
    }

    /**
     * [遥测参数]Redis—>TD同步服务
     */
    public void syncParamDataToTd() {
        final int threadNum = 10;
        final int batchSize = 30000;

        final int singleThreadSize = batchSize / threadNum;
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(threadNum);

        TimeInterval timer = DateUtil.timer();
        AtomicBoolean isSaveSuccess = new AtomicBoolean();
        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA);
                if (dataSize == 0) {
                    log.info("[遥测参数]Redis—>TD同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }
                long operateSize = Math.min(dataSize, batchSize);
                List<Object> paramDataJsons = redisService.lRange(
                        RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA
                        , 0, operateSize - 1
                );

                List<BParamData> paramDataList = paramDataJsons
                        .stream()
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
                        } catch (Exception e) {
                            isSaveSuccess.set(false);
                            log.error("[遥测参数]Redis—>TD同步服务：数据批量入库异常！", e);
                        }
                        countDownLatch.countDown();
                    });
                }

                // 等待3分钟，超时则失败
                countDownLatch.await(180, TimeUnit.SECONDS);

                long timeCost = timer.intervalMs();
                log.info("[遥测参数]Redis—>TD同步服务：同步{}条数据耗时{}ms，插入速度{}条/s", operateSize, timeCost, (1000.0 / timeCost) * operateSize);

                if (isSaveSuccess.get()) {
                    redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, operateSize);
                } else {
                    log.error("[遥测参数]Redis—>TD同步服务：数据同步失败，数据保留在Redis中");
                }
                log.info("[遥测参数]Redis—>TD同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("[遥测参数]Redis—>TD同步服务：数据同步异常！", e);
            }
        }
    }

    /**
     * [遥测包]Redis—>TD同步服务
     */
    public void syncPackageDataToTd() {
        final long batchSize = 1000;
        TimeInterval timer = DateUtil.timer();
        boolean success;

        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA);
                if (dataSize == 0) {
                    log.info("[遥测包]Redis—>TD同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }
                long operateSize = Math.min(dataSize, batchSize);
                List<BPackageData> packageDataList = redisService
                        .lRange(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, 0, operateSize - 1)
                        .stream()
                        .map(e -> JacksonUtil.parseObject(e.toString(), BPackageData.class))
                        .collect(Collectors.toList());
                timer.restart();
                try {
                    this.tdPackageDataService.saveBatch(packageDataList);
                    success = true;
                } catch (Exception e) {
                    success = false;
                    log.error("[遥测包]Redis—>TD同步服务：数据批量入库异常！", e);
                }
                long timeCost = timer.intervalMs();
                log.info("[遥测包]Redis—>TD同步服务：同步{}条数据耗时{}ms，插入速度{}条/s", operateSize, timeCost, (1000.0 / timeCost) * operateSize);
                if (success) {
                    redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, operateSize);
                } else {
                    log.error("[遥测包]Redis—>TD同步服务：数据同步失败，数据保留在Redis中");
                }
                log.info("[遥测包]Redis—>TD同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("[遥测包]Redis—>TD同步服务：数据同步异常！", e);
            }
        }
    }

    /**
     * [遥测帧]Redis—>TD同步服务
     */
    public void syncFrameDataToTd() {
        final long batchSize = 300;
        TimeInterval timer = DateUtil.timer();
        boolean success;

        for (; ; ) {
            try {
                long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA);
                if (dataSize == 0) {
                    log.info("[遥测帧]Redis—>TD同步服务：无数据等待中...");
                    ThreadUtil.safeSleep(5000);
                    continue;
                }
                long operateSize = Math.min(dataSize, batchSize);
                List<BFrameData> frameDataList = redisService
                        .lRange(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, 0, operateSize - 1)
                        .stream()
                        .map(e -> JacksonUtil.parseObject(e.toString(), BFrameData.class))
                        .collect(Collectors.toList());

                timer.restart();
                try {
                    this.tdFrameDataService.saveBatch(frameDataList);
                    success = true;
                } catch (Exception e) {
                    success = false;
                    log.error("[遥测帧]Redis—>TD同步服务：数据批量入库异常！", e);
                }
                long timeCost = timer.intervalMs();
                log.info("[遥测帧]Redis—>TD同步服务：同步{}条数据耗时{}ms，插入速度{}条/s", operateSize, timeCost, (1000.0 / timeCost) * operateSize);

                if (success) {
                    redisService.ltrim(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, operateSize);
                } else {
                    log.error("[遥测帧]Redis—>TD同步服务：数据同步失败，数据保留在Redis中");
                }
                log.info("[遥测帧]Redis—>TD同步服务：数据同步中，同步数{},余量{}", operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error("[遥测帧]Redis—>TD同步服务：数据同步异常！", e);
            }
        }
    }
}