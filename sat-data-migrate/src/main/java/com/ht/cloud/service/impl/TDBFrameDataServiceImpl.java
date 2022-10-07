package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.dao.mapper.TDBFrameDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IPGBSatelliteService;
import com.ht.cloud.service.ITDBFrameDataService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.List;
import java.util.concurrent.CountDownLatch;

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

    @Override
    public void save(BFrameData frameData) {
        this.tdFrameDataMapper.save(frameData);
    }

    @Override
    public void saveBatch(List<BFrameData> frameDataList) {
        if (CollectionUtil.isEmpty(frameDataList)) {
            log.error("TD遥测帧批量入库函数传入List为空！");
            return;
        }
        StringBuffer stringBuffer = new StringBuffer("INSERT INTO ");
        frameDataList.forEach(frameData -> {
            String sqlFormat = " b_frame_data_%s USING b_frame_data TAGS (%s) VALUES ('%s','%s',%s,'%s',%s,%s,%s) ";
            Long satelliteId = frameData.getSatelliteId();
            Timestamp satelliteTimestamp = frameData.getSatelliteTimestamp();
            String data = frameData.getFrameData();
            Integer delayFlag = frameData.getDelayFlag();
            Timestamp insertTimestamp = frameData.getInsertTimestamp();
            Boolean isValid = frameData.getIsValid();
            Long planId = frameData.getTelemetryPlanId();
            boolean deleteFlag = ObjectUtil.isNotNull(frameData.getDeleteFlag()) && frameData.getDeleteFlag();
            stringBuffer.append(String.format(sqlFormat, satelliteId, satelliteId,
                    satelliteTimestamp, data, delayFlag, insertTimestamp,
                    isValid, planId, deleteFlag));
        });
        // log.info("执行SQL：{}", stringBuffer);
        this.jdbcTemplate.execute(stringBuffer.toString());
    }

    @Override
    public void partition() {
        log.info("TD数据库：b_frame_data表开始分区...");
        List<BSatellite> satellites = pgSatelliteService.list();

        int satelliteNum = satellites.size();
        CountDownLatch countDownLatch = new CountDownLatch(satelliteNum);
        for (int i = 0; i < satelliteNum; i++) {
            int finalI = i;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BSatellite satellite = satellites.get(finalI);
                Long satelliteId = satellite.getId();
                try {
                    tdFrameDataMapper.createChildTable(satelliteId);
                    log.info("TD数据库：已创建表名为b_frame_data_{}的分区", satelliteId);
                } catch (Exception e) {
                    log.error("TD数据库：创建表名为b_param_data_" + satelliteId + "的分区失败！", e);
                }
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        log.info("TD数据库：b_frame_data表分区完毕！");
    }

    @Override
    public void createSTable() {
        this.tdFrameDataMapper.createSTable();
    }
}
