package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.TDBParamDataMapper;
import com.ht.cloud.entity.BFrameData;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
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

    private final static String SAVE_ONE_SQL_FORMAT = "b_param_data_%s_%s values ('%s','%s',%s,'%s',%s,%s,'%s',%s,%s)";

    public String getSaveOneSql(BParamData data) {
        return String.format(SAVE_ONE_SQL_FORMAT,
                data.getSatelliteId(),
                data.getParamId(),
                data.getSatelliteTimestamp(),
                data.getRawValue(),
                data.getParamValue(),
                data.getParamValueDetail(),
                data.getDelayFlag(),
                data.getErrorFlag(),
                data.getInsertTimestamp(),
                data.getTelemetryPlanId(),
                ObjectUtil.isNotNull(data.getDeleteFlag()) && data.getDeleteFlag());
    }

    private String getSaveBatchSql(List<BParamData> paramDataList) throws Exception {
        StringBuffer sqlBuff = new StringBuffer("INSERT INTO ");
        List<List<BParamData>> splitList = CollectionUtil.split(paramDataList, 1500);
        int splitSize = splitList.size();

        LocalDateTime now = LocalDateTime.now();
        List<BParamData> errorParamDataList = new ArrayList<>();
        CountDownLatch latch = new CountDownLatch(splitSize);
        for (List<BParamData> saveList : splitList) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                StringBuffer subSqlBuff = new StringBuffer();
                for (BParamData bParamData : saveList) {
                    if (ObjectUtil.isNull(bParamData)) {
                        latch.countDown();
                        continue;
                    }
                    if(bParamData.getSatelliteTime().isAfter(now)){
                        errorParamDataList.add(bParamData);
                        return;
                    }
                    subSqlBuff.append(getSaveOneSql(bParamData));
                }
                sqlBuff.append(subSqlBuff);
                //错误数据存储
                if(CollectionUtil.isNotEmpty(errorParamDataList)){
                    BParamData errorData = errorParamDataList.get(0);
                    SServiceLog serviceLog = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SAT_MIGRATE_ERROR_FRAME,errorParamDataList,errorData.getTelemetryPlanId(),errorData.getSatelliteId());
                    rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLog);
                }
                latch.countDown();
            });
        }
        latch.await();
        return sqlBuff.toString();
    }

    @Override
    public void saveBatch(List<BParamData> paramDataList) throws Exception {
        if (CollectionUtil.isEmpty(paramDataList)) {
            log.error("TD批量入库函数传入List为空！");
            return;
        }
        String saveBatchSql = this.getSaveBatchSql(paramDataList);
        this.jdbcTemplate.execute(saveBatchSql);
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
    public void createSTable() {
        this.tdParamDataMapper.createSTable();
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
    public void dropTable(Long satelliteId, Long paramId) {
        tdParamDataMapper.dropTable(satelliteId, paramId);
    }
}
