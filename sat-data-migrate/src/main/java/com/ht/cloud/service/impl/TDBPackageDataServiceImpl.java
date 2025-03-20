package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.model.entity.BPackage;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.service.IPGBPackageService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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
public class TDBPackageDataServiceImpl implements ITDBPackageDataService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TDBPackageDataMapper tdBPackageDataMapper;

    @Autowired
    private IPGBPackageService pgBPackageService;

    private final static List<TelemetryTypeEnum> typeEnumList = new ArrayList<>() {{
        add(TelemetryTypeEnum.REALTIME);
        add(TelemetryTypeEnum.DELAYED);
        add(TelemetryTypeEnum.CAN_REALTIME);
        add(TelemetryTypeEnum.CAN_DELAYED);
        add(TelemetryTypeEnum.BDS_REALTIME);
    }};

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
        this.tdBPackageDataMapper.createSTable();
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
                        tdBPackageDataMapper.createChildTable(packageId, typeEnum);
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
        return this.tdBPackageDataMapper.count(pkgIds);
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