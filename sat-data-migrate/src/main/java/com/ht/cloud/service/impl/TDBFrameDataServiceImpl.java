package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.TDBFrameDataMapper;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.entity.BFrameData;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.SServiceLog;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.service.IPGBSatelliteService;
import com.ht.cloud.service.ITDBFrameDataService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.Base64Util;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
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
public class TDBFrameDataServiceImpl implements ITDBFrameDataService {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private IPGBSatelliteService pgSatelliteService;

    @Autowired
    private TDBFrameDataMapper tdFrameDataMapper;

    @Autowired
    private RocketMQService rocketMQService;

    private final static List<TelemetryTypeEnum> typeEnumList = new ArrayList<TelemetryTypeEnum>() {{
        add(TelemetryTypeEnum.REALTIME);
        add(TelemetryTypeEnum.DELAYED);
        add(TelemetryTypeEnum.CAN_REALTIME);
        add(TelemetryTypeEnum.CAN_DELAYED);
        add(TelemetryTypeEnum.MIXED);
        add(TelemetryTypeEnum.CAN_MIXED);
    }};

    private final static String INSERT_SQL_HEADER = "INSERT INTO";
    private final static String FIELDS = " (satellite_time,data,seq,valid,insert_time,task_id) VALUES ";

    @Override
    public void saveBatch(List<BFrameData> frameDataList) throws Exception {
        if (CollectionUtil.isEmpty(frameDataList)) {
            log.error("TD遥测帧批量入库函数传入List为空！");
            return;
        }
        Instant now = Instant.now();
        List<BFrameData> errorFrameDataList = new ArrayList<>();
        StringBuffer sqlBuff = new StringBuffer(INSERT_SQL_HEADER);
        frameDataList.forEach(frameData -> {
            /* 数据正确性校验 */
            // 判断数据是否为空
            if (ObjectUtil.isNull(frameData)) {
                return;
            }
            // 判断数据字段是合理性,主要为两个字段satelliteId与satelliteTime
            Long satelliteId = frameData.getSatelliteId();
            Timestamp satelliteTime = frameData.getSatelliteTime();
            if (ObjectUtil.isNull(satelliteId)
                    || ObjectUtil.isNull(satelliteTime)
                    || satelliteTime.toInstant().isAfter(now)) {
                errorFrameDataList.add(frameData);
                return;
            }
            /* 生产插入SQL，低可读性高性能拼接 */
            sqlBuff.append(" b_frame_data_")
                    .append(satelliteId)
                    .append("_")
                    .append(frameData.getType())
                    .append(FIELDS)
                    .append("(")
                    .append(satelliteTime.getTime())
                    .append(",'")
                    .append(Base64Util.encodeToString(frameData.getData(), false))
                    .append("',")
                    .append(frameData.getSeq())
                    .append(",")
                    .append(frameData.getValid())
                    .append(",")
                    .append(frameData.getInsertTime().getTime())
                    .append(",")
                    .append(frameData.getTaskId())
                    .append(")");
        });

        /* 避免插入空数据 */
        if (!INSERT_SQL_HEADER.equals(sqlBuff.toString())) {
            // log.info("执行SQL：{}", sqlBuff);
            try {
                this.jdbcTemplate.execute(sqlBuff.toString());
            } catch (UncategorizedSQLException e) {
                log.error("遥测帧数据批量入库异常！");
                String cause = e.getCause().getMessage();
                /* 如果表不存在则自动建表 */
                if (cause.contains("Table does not exist")) {
                    log.info("存在遥测帧表未分区！");
                    // 根据建立对应参数分区
                    List<Long> satelliteIds = frameDataList.stream().map(BFrameData::getSatelliteId).collect(Collectors.toList());
                    this.partition(satelliteIds);
                } else {
                    e.printStackTrace();
                }
                /* 重试入库 */
                throw new RuntimeException(e);
            }
        }

        /* 错误数据存储 */
        if (CollectionUtil.isNotEmpty(errorFrameDataList)) {
            BFrameData errorData = errorFrameDataList.get(0);
            SServiceLog serviceLog = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SAT_MIGRATE_ERROR_FRAME, errorFrameDataList, errorData.getTaskId(), errorData.getSatelliteId());
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, serviceLog);
        }
    }

    @Override
    public void partition(List<Long> satelliteIdList) {
        log.info("TD数据库：b_frame_data表开始分区...");
        /* 数据去重 */
        satelliteIdList = satelliteIdList.stream().distinct().collect(Collectors.toList());

        /* 遥测帧表分区 */
        int satelliteNum = satelliteIdList.size();
        CountDownLatch countDownLatch = new CountDownLatch(satelliteNum);
        for (int i = 0; i < satelliteNum; i++) {
            int finalI = i;
            List<Long> finalSatelliteIdList = satelliteIdList;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                Long satelliteId = finalSatelliteIdList.get(finalI);
                typeEnumList.forEach(typeEnum -> {
                    try {
                        tdFrameDataMapper.createChildTable(satelliteId, typeEnum);
                        log.info("TD数据库：已创建表名为b_frame_data_{}_{}的分区", satelliteId, typeEnum.getType());
                    } catch (Exception e) {
                        log.error("TD数据库：已创建表名为b_frame_data_{}_{}的分区失败！", satelliteId, typeEnum.getType());
                        e.printStackTrace();
                    }
                });
                countDownLatch.countDown();
            });
        }

        ThreadUtil.safeAwait(countDownLatch);
    }

    @Override
    public void partition() {
        List<Long> satelliteIds = pgSatelliteService.list()
                .stream().map(BSatellite::getId)
                .collect(Collectors.toList());
        this.partition(satelliteIds);
    }

    @Override
    public void createSTable() {
        this.tdFrameDataMapper.createSTable();
    }

}
