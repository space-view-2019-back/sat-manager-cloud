package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.TDBPackageDataMapper;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.IPGBPackageService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.ServiceLogUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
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
    private IPGBPackageService pgPackageService;

    @Autowired
    private TDBPackageDataMapper tdPackageDataMapper;

    private final static String INSERT_SQL_HEADER = "INSERT INTO";
    private final static String FIELDS = " (satellite_time,package_data,delay_flag,valid_flag,insert_time,task_id) VALUES ";


    @Autowired
    private RocketMQService rocketMQService;


    @Override
    public void saveBatch(List<BPackageData> packageDataList) throws Exception {
        if (CollectionUtil.isEmpty(packageDataList)) {
            log.error("TD遥测包批量入库函数传入List为空！");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<BPackageData> errorPackageDataList = new ArrayList<>();
        StringBuffer sqlBuff = new StringBuffer(INSERT_SQL_HEADER);
        packageDataList.forEach(packageData -> {
            /* 数据正确性校验 */
            // 判断数据是否为空
            if (ObjectUtil.isNull(packageData)) {
                return;
            }
            // 判断数据字段是合理性,主要为三个字段satelliteId、packageId、satelliteTime
            Long satelliteId = packageData.getSatelliteId();
            Long packageId = packageData.getPackageId();
            LocalDateTime satelliteTime = packageData.getSatelliteTime();
            if (ObjectUtil.isNull(satelliteId)
                    || ObjectUtil.isNull(packageId)
                    || ObjectUtil.isNull(satelliteTime)
                    || satelliteTime.isAfter(now)) {
                errorPackageDataList.add(packageData);
                return;
            }
            /* 生产插入SQL，低可读性高性能拼接 */
            sqlBuff.append(" b_package_data_")
                    .append(satelliteId)
                    .append("_")
                    .append(packageId)
                    .append(FIELDS)
                    .append("(")
                    .append(packageData.getSatelliteTime().toInstant(ZoneOffset.of("+8")).toEpochMilli())
                    .append(",")
                    .append("'").append(packageData.getPackageData()).append("'")
                    .append(",")
                    .append(packageData.getDelayFlag())
                    .append(",")
                    .append(packageData.getValidFlag())
                    .append(",")
                    .append(packageData.getInsertTime().toInstant(ZoneOffset.of("+8")).toEpochMilli())
                    .append(",")
                    .append(packageData.getTaskId())
                    .append(")");
        });

        /* 避免插入空数据 */
        if (!INSERT_SQL_HEADER.equals(sqlBuff.toString())) {
//            log.info("执行SQL：{}", sqlBuff);
            try {
                this.jdbcTemplate.execute(sqlBuff.toString());
            } catch (UncategorizedSQLException e) {
                log.error("遥测包数据批量入库异常！存在遥测包表未分区！");
                String cause = e.getCause().getMessage();
                /* 如果表不存在则自动建表 */
                if (cause.contains("Table does not exist")) {
                    // packageDataList转packageList
                    List<BPackage> packages = new ArrayList<>();
                    packageDataList.forEach(packageData -> {
                        BPackage pkg = new BPackage();
                        pkg.setId(packageData.getPackageId());
                        pkg.setSatelliteId(packageData.getSatelliteId());
                        packages.add(pkg);
                    });
                    // 根据建立对应遥测包分区
                    this.partition(packages);
                }
                /* 重试入库 */
                this.saveBatch(packageDataList);
            }
        }

        /* 错误数据存储 */
        if (CollectionUtil.isNotEmpty(errorPackageDataList)) {
            BPackageData errorData = errorPackageDataList.get(0);
            SServiceLog serviceLog = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SAT_MIGRATE_ERROR_PACKAGE, errorPackageDataList, errorData.getTaskId(), errorData.getSatelliteId());
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLog);
        }
    }

    @Override
    public void createSTable() {
        this.tdPackageDataMapper.createSTable();
    }

    @Override
    public void partition() {
        log.info("TD数据库：b_package_data表开始分区...");
        this.partition(pgPackageService.list());
        log.info("TD数据库：b_package_data表分区完毕！");
    }

    @Override
    public void partition(List<BPackage> packages) {
        /* 根据BPackage对象去重 */
        packages = packages.stream()
                .collect(Collectors.collectingAndThen(
                        Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(o -> o.getSatelliteId() + "_" + o.getId()))), ArrayList::new
                ));


        int packageDataNum = packages.size();
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(10);
        CountDownLatch countDownLatch = new CountDownLatch(packageDataNum);
        for (int i = 0; i < packageDataNum; i++) {
            int finalI = i;
            List<BPackage> finalPackages = packages;
            fixedThreadPool.execute(() -> {
                BPackage pkg = finalPackages.get(finalI);
                Long packageId = pkg.getId();
                Long satelliteId = pkg.getSatelliteId();
                try {
                    tdPackageDataMapper.createChildTable(satelliteId, packageId);
                    log.info("TD数据库：已创建表名为b_package_data_{}_{}的分区", satelliteId, packageId);
                } catch (Exception e) {
                    log.error("TD数据库：创建表名为b_package_data_" + satelliteId + "_" + packageId + "的分区失败！", e);
                }
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void dropTable(Long satelliteId, Long packageId) {
        this.tdPackageDataMapper.dropTable(satelliteId, packageId);
    }

}
