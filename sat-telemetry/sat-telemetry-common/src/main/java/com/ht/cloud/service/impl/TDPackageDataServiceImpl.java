package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.factory.VirtualThreadExecutorSingleton;
import com.ht.cloud.model.entity.BPackage;
import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.service.IBPackageDataService;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-28
 */
@Slf4j
@Service
@DS("tdMaster")
public class TDPackageDataServiceImpl implements ITDBPackageDataService {

    @Autowired
    private TDBPackageDataMapper tdPackageDataMapper;

    @Autowired
    private IBPackageDataService pgPackageDataService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private IBPackageService pgBPackageService;

    private final static List<TelemetryTypeEnum> typeEnumList = new ArrayList<>() {{
        add(TelemetryTypeEnum.REALTIME);
        add(TelemetryTypeEnum.DELAYED);
        add(TelemetryTypeEnum.CAN_REALTIME);
        add(TelemetryTypeEnum.CAN_DELAYED);
    }};

    /**
     * 查询遥测包数据
     *
     * @param packageIds                 查询的遥测包id
     * @param timeType                   查询时间类型
     * @param dataTypes                  查询数据类型
     * @param showErrorSatelliteTimeData 是否显示星时错误数据
     * @param startTime                  查询开始时间
     * @param endTime                    查询结束时间
     */
    @Override
    public Set<BPackageData> query(Long[] packageIds,
                                   TimeTypeEnum timeType, TelemetryTypeEnum[] dataTypes, Boolean showErrorSatelliteTimeData,
                                   LocalDateTime startTime, LocalDateTime endTime) {
        TimeInterval timer = DateUtil.timer(true);
        timer.start("遥测包查询耗时");

        /* 查询时间按天拆分 */
        List<LocalDateTime[]> timeSplitList = DateUtil.splitByDay(startTime, endTime, 1);
        int splitSize = timeSplitList.size();

        /* 开始分页查询 */
        // 创建一个比较器，首先根据packageId排序，然后根据satelliteTime排序
        Comparator<BPackageData> comparator = Comparator
                .comparing(BPackageData::getPackageId)
                .thenComparing(BPackageData::getSatelliteTime);
        // 使用ConcurrentSkipListSet并传入比较器
        Set<BPackageData> result = new ConcurrentSkipListSet<>(comparator);
        CountDownLatch countDownLatch = new CountDownLatch(splitSize);
        for (LocalDateTime[] timeCondition : timeSplitList) {
            VirtualThreadExecutorSingleton
                    .getInstance()
                    .execute(() -> {
                        try {
                            /* 从PostgreSQL中查询星时错误数据 */
                            if (showErrorSatelliteTimeData) {
                                result.addAll(pgPackageDataService.query(packageIds, timeType, dataTypes, startTime, endTime));
                            }

                            /* 从TDengine中查询数据 */
                            LocalDateTime insertStartTime;
                            LocalDateTime insertEndTime;
                            Long insertStartUnixTime = null;
                            Long insertEndUnixTime = null;
                            if (timeType == TimeTypeEnum.INSERT_TIME) {
                                /* 根据插入时间查询 */
                                insertStartTime = timeCondition[0];
                                insertEndTime = timeCondition[1];
                                insertStartUnixTime = DateUtil.getUnixTime(insertStartTime);
                                insertEndUnixTime = DateUtil.getUnixTime(insertEndTime);
                                // 先根据星时查询（插入时间外扩1天），再根据插入时间查
                                timeCondition[0] = insertStartTime.minusDays(1);
                                timeCondition[1] = insertEndTime.plusDays(1);
                            }
                            result.addAll(tdPackageDataMapper.query(packageIds, dataTypes,
                                    DateUtil.getUnixTime(timeCondition[0]), DateUtil.getUnixTime(timeCondition[1]),
                                    insertStartUnixTime, insertEndUnixTime));
                        } catch (Exception e) {
                            e.printStackTrace();
                        } finally {
                            countDownLatch.countDown();
                        }
                    });
        }

        ThreadUtil.safeAwait(countDownLatch);
        log.info("遥测包查询耗时{}ms，查询数量{}条", DateUtil.nano2ms(timer.interval("遥测包查询耗时")), result.size());
        return result;
    }

    /**
     * 执行批量保存操作，将指定的SQL语句执行入库操作。
     *
     * @param sql 要执行的SQL语句，用于批量保存数据
     * @throws Exception 如果执行过程中发生异常，则抛出Exception异常
     */
    @Override
    public void saveBatch(String sql) throws Exception {
        try {
            this.jdbcTemplate.execute(sql);
        } catch (UncategorizedSQLException e) {
            log.error("遥测包数据批量入库异常！");
            String cause = e.getCause().getMessage();
            /* 如果表不存在则自动建表 */
            if (cause.contains("Table does not exist")) {
                log.error("存在遥测包表未分区！");
                this.partition(pgBPackageService.list()
                        .stream()
                        .map(BPackage::getId)
                        .collect(Collectors.toSet()));
                this.saveBatch(sql);
            }
            throw e;
        } catch (Exception e) {
            throw e;
        }
    }

    /**
     * 创建TDengine数据库的超级表。
     */
    @Override
    public void createSTable() {
        this.tdPackageDataMapper.createSTable();
    }

    /**
     * 为指定的包ID集合创建分区表。
     *
     * @param packageIds 要创建分区表的包ID集合
     */
    @Override
    public void partition(Set<Long> packageIds) {
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(16);
        CountDownLatch countDownLatch = new CountDownLatch(packageIds.size());
        packageIds.forEach(packageId -> {
            fixedThreadPool.execute(() -> {
                typeEnumList.forEach(typeEnum -> {
                    try {
                        tdPackageDataMapper.createChildTable(packageId, typeEnum);
                        log.info("TD数据库：已创建表名为package_data_{}_{}的分区", packageId, typeEnum.getType());
                    } catch (Exception e) {
                        e.printStackTrace();
                        log.error("TD数据库：已创建表名为package_data_{}_{}的分区失败！", packageId, typeEnum.getType());
                    }
                });
                countDownLatch.countDown();
            });
        });

        ThreadUtil.safeAwait(countDownLatch);
    }

    /**
     * 创建数据库索引。
     */
    @Override
    public void createIndex() {
        this.safeExecute("create index type_index on b_package_data(type)");
    }

    /**
     * 删除指定包ID的所有分区表。
     *
     * @param packageId 要删除分区表的包ID
     */
    @Override
    public void dropTables(Long packageId) {
        for (TelemetryTypeEnum telemetryTypeEnum : typeEnumList) {
            log.info("删除包{} 类型{}", packageId, telemetryTypeEnum.getDesc());
            this.safeExecute(MessageFormat.format("drop table b_package_data_{0}_{1}", packageId.toString(), telemetryTypeEnum.getType()));
        }
    }

    /**
     * 根据统计某卫星的遥测包数量
     */
    @Override
    public long count(Long satelliteId) {
        Set<Long> pkgIds = this.pgBPackageService
                .lambdaQuery()
                .eq(BPackage::getSatelliteId, satelliteId)
                .list()
                .stream()
                .map(BPackage::getId)
                .collect(Collectors.toSet());
        if (pkgIds.isEmpty()) {
            return 0;
        }
        return this.tdPackageDataMapper.count(pkgIds);
    }

    /**
     * 执行SQL语句并忽略任何异常。
     *
     * @param sql 要执行的SQL语句
     */
    private void safeExecute(String sql) {
        try {
            this.jdbcTemplate.execute(sql);
        } catch (Exception e) {
            // do nothing
        }
    }
}
