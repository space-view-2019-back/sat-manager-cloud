package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.TDBParamDataMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.PGBParam;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IPGBCustomizedParamService;
import com.ht.cloud.service.IPGBParamService;
import com.ht.cloud.service.ITDBParamDataService;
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
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
public class TDBParamDataServiceImpl implements ITDBParamDataService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private IPGBParamService pgParamService;

    @Autowired
    private IPGBCustomizedParamService pgCustomizedParamService;

    @Autowired
    private TDBParamDataMapper tdParamDataMapper;

    @Autowired
    public RocketMQService rocketMQService;

    private final static String INSERT_SQL_HEADER = "INSERT INTO";
    private final static String FIELDS = " (satellite_time,raw_value,param_value,param_value_detail,delay_flag,error_flag,insert_time,task_id) VALUES ";

    @Override
    public void saveBatch(List<BParamData> paramDataList) throws Exception {
        if (CollectionUtil.isEmpty(paramDataList)) {
            log.error("TD批量入库函数传入List为空！");
            return;
        }
        StringBuffer sqlBuff = new StringBuffer(INSERT_SQL_HEADER);
        List<List<BParamData>> splitList = CollectionUtil.split(paramDataList, 1500);
        int splitSize = splitList.size();

        LocalDateTime now = LocalDateTime.now();
        List<BParamData> errorParamDataList = new ArrayList<>();
        CountDownLatch latch = new CountDownLatch(splitSize);
        for (List<BParamData> saveList : splitList) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                StringBuffer subSqlBuff = new StringBuffer();
                for (BParamData paramData : saveList) {
                    /* 数据正确性校验 */
                    // 判断数据是否为空
                    if (ObjectUtil.isNull(paramData)) {
                        continue;
                    }
                    // 判断数据字段是合理性,主要为三个字段satelliteId、paramId、satelliteTime
                    Long satelliteId = paramData.getSatelliteId();
                    Long paramId = paramData.getParamId();
                    LocalDateTime satelliteTime = paramData.getSatelliteTime();
                    if (ObjectUtil.isNull(satelliteId)
                            || ObjectUtil.isNull(paramId)
                            || ObjectUtil.isNull(satelliteTime)
                            || satelliteTime.isAfter(now)) {
                        errorParamDataList.add(paramData);
                        continue;
                    }
                    /* 生产插入SQL，低可读性高性能拼接 */
                    subSqlBuff.append(" b_param_data_")
                            .append(satelliteId)
                            .append("_")
                            .append(paramData.getParamId())
                            .append(FIELDS)
                            .append("(")
                            .append(paramData.getSatelliteTime().toInstant(ZoneOffset.of("+8")).toEpochMilli())
                            .append(",")
                            .append("'").append(paramData.getRawValue()).append("'")
                            .append(",")
                            .append(paramData.getParamValue())
                            .append(",")
                            .append("'").append(paramData.getParamValueDetail()).append("'")
                            .append(",")
                            .append(paramData.getDelayFlag())
                            .append(",")
                            .append(paramData.getErrorFlag())
                            .append(",")
                            .append(paramData.getInsertTime().toInstant(ZoneOffset.of("+8")).toEpochMilli())
                            .append(",")
                            .append(paramData.getTaskId())
                            .append(")");
                }
                sqlBuff.append(subSqlBuff);
                latch.countDown();
            });
        }
        latch.await();

        /* 避免插入空数据 */
        if (!INSERT_SQL_HEADER.equals(sqlBuff.toString())) {
            // log.info("执行SQL：{}", sqlBuff);
            try {
                this.jdbcTemplate.execute(sqlBuff.toString());
            } catch (UncategorizedSQLException e) {
                log.error("遥测参数数据批量入库异常！存在遥测参数表未分区！");
                String cause = e.getCause().getMessage();
                /* 如果表不存在则自动建表 */
                if (cause.contains("Table does not exist")) {
                    // 根据建立对应参数分区
                    partition(paramDataList);
                }
                /* 重试入库 */
                this.saveBatch(paramDataList);
            }
        }

        /* 错误数据存储 */
        if (CollectionUtil.isNotEmpty(errorParamDataList)) {
            BParamData errorData = errorParamDataList.get(0);
            SServiceLog serviceLog = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SAT_MIGRATE_ERROR_PARAM, errorParamDataList, errorData.getTaskId(), errorData.getSatelliteId());
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLog);
        }
    }

    @Override
    public void createSTable() {
        this.tdParamDataMapper.createSTable();
    }

    @Override
    public void partition() {
        log.info("TD数据库：b_param_data表开始分区...");
        List<PGBParam> paramList = pgParamService.list();

        pgCustomizedParamService.list().forEach(bCustomizedParam -> {
            PGBParam param = new PGBParam();
            param.setSatelliteId(bCustomizedParam.getSatelliteId());
            param.setId(bCustomizedParam.getId());
            paramList.add(param);
        });

        int paramDataNum = paramList.size();
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(20);
        CountDownLatch countDownLatch = new CountDownLatch(paramDataNum);
        for (int i = 0; i < paramDataNum; i++) {
            int finalI = i;
            fixedThreadPool.execute(() -> {
                PGBParam param = paramList.get(finalI);
                Long paramId = param.getId();
                Long satelliteId = param.getSatelliteId();
                try {
                    tdParamDataMapper.createChildTable(satelliteId, paramId);
                    log.info("TD数据库：已创建表名为b_param_data_{}_{}的分区", satelliteId, paramId);
                } catch (Exception e) {
                    log.error("TD数据库：创建表名为b_param_data_" + satelliteId + "_" + paramId + "的分区失败！", e);
                }
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        log.info("TD数据库：b_param_data表分区完毕！");
    }

    @Override
    public void partition(List<BParamData> paramDataList) {
        int paramDataNum = paramDataList.size();
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(20);
        CountDownLatch countDownLatch = new CountDownLatch(paramDataNum);
        for (int i = 0; i < paramDataNum; i++) {
            int finalI = i;
            fixedThreadPool.execute(() -> {
                BParamData paramData = paramDataList.get(finalI);
                Long paramId = paramData.getParamId();
                Long satelliteId = paramData.getSatelliteId();
                try {
                    tdParamDataMapper.createChildTable(satelliteId, paramId);
                    log.info("TD数据库：已创建表名为b_param_data_{}_{}的分区", satelliteId, paramId);
                } catch (Exception e) {
                    log.error("TD数据库：创建表名为b_param_data_" + satelliteId + "_" + paramId + "的分区失败！", e);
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
    public void partitionAit(List<PGBParam> paramDataList) {
        int paramDataNum = paramDataList.size();
        ExecutorService fixedThreadPool = Executors.newFixedThreadPool(20);
        CountDownLatch countDownLatch = new CountDownLatch(paramDataNum);
        for (int i = 0; i < paramDataNum; i++) {
            int finalI = i;
            fixedThreadPool.execute(() -> {
                PGBParam paramData = paramDataList.get(finalI);
                Long paramId = paramData.getId();
                Long satelliteId = paramData.getSatelliteId();
                try {
                    tdParamDataMapper.createChildTable(satelliteId, paramId);
                    log.info("TD数据库：已创建表名为b_param_data_{}_{}的分区", satelliteId, paramId);
                } catch (Exception e) {
                    log.error("TD数据库：创建表名为b_param_data_" + satelliteId + "_" + paramId + "的分区失败！", e);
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
    public void dropTable(Long satelliteId, Long paramId) {
        tdParamDataMapper.dropTable(satelliteId, paramId);
    }

}
