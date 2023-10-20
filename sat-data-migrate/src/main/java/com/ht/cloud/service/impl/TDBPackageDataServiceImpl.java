package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.utils.Base64Util;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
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

    private final static String INSERT_SQL_HEADER = "INSERT INTO";
    private final static String FIELDS = " (satellite_time,data,valid,insert_time) VALUES ";

    private final static List<TelemetryTypeEnum> typeEnumList = new ArrayList<>() {{
        add(TelemetryTypeEnum.REALTIME);
        add(TelemetryTypeEnum.DELAYED);
        add(TelemetryTypeEnum.CAN_REALTIME);
        add(TelemetryTypeEnum.CAN_DELAYED);
    }};

    @Override
    public void saveBatch(List<BPackageData> packageDataList) throws Exception {
        if (CollectionUtil.isEmpty(packageDataList)) {
            log.error("TD遥测包批量入库函数传入List为空！");
            return;
        }
        long now = System.currentTimeMillis();
        StringBuffer sqlBuff = new StringBuffer(INSERT_SQL_HEADER);
        packageDataList.forEach(packageData -> {
            /* 数据正确性校验 */
            // 判断数据是否为空
            if (ObjectUtil.isNull(packageData)) {
                return;
            }
            // 判断数据字段是合理性,主要为三个字段packageId、type、satelliteTime
            Long packageId = packageData.getPackageId();
            byte type = packageData.getType();

            Timestamp satelliteTime = packageData.getSatelliteTime();
            if (ObjectUtil.isNull(packageId)
                    || ObjectUtil.isNull(type)
                    || ObjectUtil.isNull(satelliteTime)
                    || satelliteTime.getTime() > now) {
                return;
            }

            /* 生产插入SQL，低可读性高性能拼接 */
            sqlBuff.append(" b_package_data_")
                    .append(packageId)
                    .append("_")
                    .append(type)
                    .append(FIELDS)
                    .append("(")
                    .append(satelliteTime.getTime())
                    .append(",'")
                    .append(Base64Util.encodeToString(packageData.getData(), false))
                    .append("',")
                    .append(packageData.getValid())
                    .append(",")
                    .append(packageData.getInsertTime().getTime())
                    .append(")");
        });

        /* 避免插入空数据 */
        if (!INSERT_SQL_HEADER.contentEquals(sqlBuff)) {
//            log.info("执行SQL：{}", sqlBuff);
            try {
                this.jdbcTemplate.execute(sqlBuff.toString());
            } catch (UncategorizedSQLException e) {
                log.error("遥测包数据批量入库异常！");
                String cause = e.getCause().getMessage();
                /* 如果表不存在则自动建表 */
                if (cause.contains("Table does not exist")) {
                    log.error("存在遥测包表未分区！");
                    this.partition(packageDataList.stream()
                            .map(BPackageData::getPackageId)
                            .collect(Collectors.toSet()));
                } else {
                    e.printStackTrace();
                }
                /* 重试入库 */
                throw new RuntimeException(e);
            }
        }
    }

    @Override
    public void createSTable() {
        this.tdBPackageDataMapper.createSTable();
    }

    @Override
    public void partition(Set<Long> packageIds) {
        int packageDataNum = packageIds.size();

        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(10);
        CountDownLatch countDownLatch = new CountDownLatch(packageDataNum);
        packageIds.forEach(packageId -> {
            fixedThreadPool.execute(() -> {
                typeEnumList.forEach(typeEnum -> {
                    try {
                        tdBPackageDataMapper.createChildTable(packageId, typeEnum);
                        log.info("TD数据库：已创建表名为package_data_{}_{}的分区", packageId, typeEnum.getType());
                    } catch (Exception e) {
                        log.error("TD数据库：已创建表名为package_data_{}_{}的分区失败！", packageId, typeEnum.getType());
                        e.printStackTrace();
                    }
                });
                countDownLatch.countDown();

            });
        });

        ThreadUtil.safeAwait(countDownLatch);
    }

    @Override
    public void createIndex() {
        try {
            this.jdbcTemplate.execute("create index type_index on b_package_data(type)");
        } catch (Exception e) {
        }
    }

    @Override
    public void dropTables(Long packageId) {
        for (TelemetryTypeEnum telemetryTypeEnum : typeEnumList) {
            try {
                this.jdbcTemplate.execute(MessageFormat.format("drop table b_package_data_{0}_{1}", packageId.toString(), telemetryTypeEnum.getType()));
            } catch (Exception e) {
            }
        }
    }
}