package com.ht.cloud.lifecycle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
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
    private IPGBFrameDataService pgFrameDataService;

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
        new ArrayList<SyncConfig>() {{
            add(new SyncConfig(DatabaseTypeEnum.POSTGRE_SQL, DataTypeEnum.FRAME_DATA, 2, 6000, RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_FRAMEDATA));
            add(new SyncConfig(DatabaseTypeEnum.POSTGRE_SQL, DataTypeEnum.PACKAGE_DATA, 4, 12000, RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PACKAGEDATA));
            add(new SyncConfig(DatabaseTypeEnum.POSTGRE_SQL, DataTypeEnum.PARAM_DATA, 10, 30000, RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_PARAMDATA));

            add(new SyncConfig(DatabaseTypeEnum.TDENGINE, DataTypeEnum.FRAME_DATA, 2, 6000, RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA));
            add(new SyncConfig(DatabaseTypeEnum.TDENGINE, DataTypeEnum.PACKAGE_DATA, 4, 12000, RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA));
            add(new SyncConfig(DatabaseTypeEnum.TDENGINE, DataTypeEnum.PARAM_DATA, 10, 30000, RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA));
        }}.forEach(syncConfig -> new Thread(() -> syncData(syncConfig)).start());
    }

    /**
     * @param syncConfig 数据同步配置
     */
    public void syncData(SyncConfig syncConfig) {
        final DatabaseTypeEnum databaseTypeEnum = syncConfig.getDatabaseTypeEnum();
        final DataTypeEnum dataTypeEnum = syncConfig.getDataTypeEnum();
        final int threadNum = syncConfig.getThreadNum();
        final int batchSize = syncConfig.getBatchSize();
        final String redisKey = syncConfig.getRedisKey();

        final int singleThreadSize = batchSize / threadNum;
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(threadNum);

        TimeInterval timer = DateUtil.timer();
        AtomicBoolean isSaveSuccess = new AtomicBoolean();
        for (; ; ) {
            try {
                long dataSize = redisService.lSize(redisKey);
                if (dataSize == 0) {
                    log.info("[{}]Redis—>{}同步服务：无数据等待中...", dataTypeEnum.getDesc(), databaseTypeEnum.getDesc());
                    ThreadUtil.safeSleep(5000);
                    continue;
                }
                long operateSize = Math.min(dataSize, batchSize);
                List<Object> dataJsonList = redisService.lRange(redisKey, 0, operateSize - 1);
                List<List<Object>> splitDataList = CollectionUtil.split(dataJsonList, singleThreadSize);

                timer.restart();
                CountDownLatch countDownLatch = new CountDownLatch(splitDataList.size());
                isSaveSuccess.set(true);
                for (List<Object> dataToSave : splitDataList) {
                    fixedThreadPool.execute(() -> {
                        try {
                            switch (dataTypeEnum) {
                                case FRAME_DATA: {
                                    List<BFrameData> frameDataList = dataToSave.stream()
                                            .map(e -> JacksonUtil.parseObject(e.toString(), BFrameData.class))
                                            .collect(Collectors.toList());
                                    if (databaseTypeEnum == DatabaseTypeEnum.TDENGINE) {
                                        this.tdFrameDataService.saveBatch(frameDataList);
                                    } else if (databaseTypeEnum == DatabaseTypeEnum.POSTGRE_SQL) {
                                        this.pgFrameDataService.saveBatch(frameDataList);
                                    }
                                    break;
                                }
                                case PACKAGE_DATA: {
                                    List<BPackageData> packageDataList = dataToSave.stream()
                                            .map(e -> JacksonUtil.parseObject(e.toString(), BPackageData.class))
                                            .collect(Collectors.toList());
                                    if (databaseTypeEnum == DatabaseTypeEnum.TDENGINE) {
                                        this.tdPackageDataService.saveBatch(packageDataList);
                                    } else if (databaseTypeEnum == DatabaseTypeEnum.POSTGRE_SQL) {
                                        this.pgPackageDataService.saveBatch(packageDataList);
                                    }
                                    break;
                                }
                                case PARAM_DATA: {
                                    List<BParamData> paramDataList = dataToSave.stream()
                                            .map(e -> JacksonUtil.parseObject(e.toString(), BParamData.class))
                                            .collect(Collectors.toList());
                                    if (databaseTypeEnum == DatabaseTypeEnum.TDENGINE) {
                                        this.tdParamDataService.saveBatch(paramDataList);
                                    } else if (databaseTypeEnum == DatabaseTypeEnum.POSTGRE_SQL) {
                                        this.pgParamDataService.saveBatch(paramDataList);
                                    }
                                    break;
                                }
                            }

                        } catch (Exception e) {
                            isSaveSuccess.set(false);
                            log.error(String.format("[%s]Redis—>%s同步服务：数据批量入库异常！", dataTypeEnum.getDesc(), databaseTypeEnum.getDesc()), e);
                        }
                        countDownLatch.countDown();
                    });
                }

                // 等待3分钟，超时则失败
                ThreadUtil.safeAwait(countDownLatch, 180, TimeUnit.SECONDS);

                long timeCost = timer.intervalMs();
                log.info("[{}]Redis—>{}同步服务：同步{}条数据耗时{}ms，插入速度{}条/s",
                        dataTypeEnum.getDesc(), databaseTypeEnum.getDesc(), operateSize, timeCost, (1000.0 / timeCost) * operateSize);

                if (isSaveSuccess.get()) {
                    redisService.ltrim(redisKey, operateSize);
                } else {
                    log.error("[{}]Redis—>{}同步服务：数据同步失败，数据保留在Redis中", dataTypeEnum.getDesc(), databaseTypeEnum.getDesc());
                }
                log.info("[{}]Redis—>{}同步服务：数据同步中，同步数{},余量{}",
                        dataTypeEnum.getDesc(), databaseTypeEnum.getDesc(), operateSize, dataSize - operateSize);
            } catch (Exception e) {
                log.error(String.format("[%s]Redis—>%s同步服务：数据同步异常！", dataTypeEnum.getDesc(), databaseTypeEnum.getDesc()), e);
            }
        }
    }

    @AllArgsConstructor
    public enum DataTypeEnum {
        FRAME_DATA(1, "遥测帧"),
        PACKAGE_DATA(2, "遥测包"),
        PARAM_DATA(3, "遥测参数");

        @Setter
        @EnumValue
        private Integer type;

        @Getter
        @Setter
        private String desc;

        @JsonCreator
        public static DataTypeEnum getEnumByType(Integer type) {
            DataTypeEnum[] enums = DataTypeEnum.values();
            for (DataTypeEnum temp : enums) {
                if (temp.type.equals(type)) {
                    return temp;
                }
            }
            return null;
        }

        @JsonValue
        public Integer getType() {
            return type;
        }
    }

    @AllArgsConstructor
    public enum DatabaseTypeEnum {
        POSTGRE_SQL(1, "PostgreSQL"),
        TDENGINE(2, "TDengine");

        @Setter
        @EnumValue
        private Integer type;

        @Getter
        @Setter
        private String desc;

        @JsonCreator
        public static DatabaseTypeEnum getEnumByType(Integer type) {
            DatabaseTypeEnum[] enums = DatabaseTypeEnum.values();
            for (DatabaseTypeEnum temp : enums) {
                if (temp.type.equals(type)) {
                    return temp;
                }
            }
            return null;
        }

        @JsonValue
        public Integer getType() {
            return type;
        }
    }

    @Data
    @AllArgsConstructor
    public static class SyncConfig {
        private DatabaseTypeEnum databaseTypeEnum;

        private DataTypeEnum dataTypeEnum;

        private int threadNum;

        private int batchSize;

        private String redisKey;
    }
}