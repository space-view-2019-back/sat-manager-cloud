package com.ht.cloud.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BFrameDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.quartz.QuartzFactory;
import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.StrUtil;

import lombok.extern.log4j.Log4j;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Slf4j
@Service
public class BFrameDataServiceImpl extends ServiceImpl<BFrameDataMapper, BFrameData> implements IBFrameDataService {

    @Autowired
    BFrameDataMapper frameDataMapper;

    @Override
    public boolean saveIntoPartitionIfNotExist(BFrameData entity) {
        boolean result = false;
        /* 先去数据库查询遥测帧是否已经存在 */
        String frameData = entity.getFrameData();
        LambdaQueryWrapper<BFrameData> lambdaQueryWrapper = Wrappers.lambdaQuery();
        lambdaQueryWrapper.eq(BFrameData::getFrameData, frameData).last("limit 1");
        Integer isExist = frameDataMapper.isExist(lambdaQueryWrapper);
        if (isExist != null) {
            return result;
        }
        /* 插入数据到分区表 */
        try {
            result = this.save(entity);
        } catch (Exception e) {// 若报错 则说明对应的分区尚未建立 先建立分区
            /* 创建分区 */
            this.createInsertTimeRangePartitionTable(entity.getSatelliteId(), entity.getInsertTime());
            /* 创建分区后重新插入 */
            result = this.save(entity);
        }
        return result;
    }

    @Override
    public void createSatelliteIdListPartitionTable(Long satelliteId) {
        try {
            frameDataMapper.createSatelliteIdListPartitionTable(satelliteId);
            log.info("创建表名为b_frame_data_" + satelliteId + "的分区");
        } catch (Exception e) {
            // log.error("ERROR：创建表名为b_frame_data_" + satelliteId + "的分区失败！", e);
        }
    }

    @Override
    public void createInsertTimeRangePartitionTable(Long satelliteId, LocalDateTime startTime) {
        LocalDateTime beginRange = DateUtil.beginOfMonth(startTime);

        /* 生成tableInfo */
        String year = String.valueOf(beginRange.getYear());
        String month = StrUtil.padPre(String.valueOf(beginRange.getMonthValue()), 2, '0');
        String day = StrUtil.padPre(String.valueOf(beginRange.getDayOfMonth()), 2, '0');
        String tableInfo = StrUtil.concat(true, year, month, day);

        /* 生成endTime */
        LocalDateTime endRange = beginRange.plusMonths(1);
        String beginRangeStr = DateUtil.formatByDefault(beginRange);
        String endRangeStr = DateUtil.formatByDefault(endRange);
        try {
            frameDataMapper.createInsertTimeRangePartitionTable(satelliteId, tableInfo, beginRangeStr, endRangeStr);
            log.info("创建表名为b_frame_data_" + satelliteId + "_" + tableInfo + "，分区为" + beginRangeStr + "到" + endRangeStr + "的分区");
        } catch (Exception e) {
            // log.error("ERROR：创建表名为b_frame_data_" + satelliteId + "_" + tableInfo + "，分区为" + beginRangeStr + "到" + endRangeStr + "的分区失败！", e);
        }
    }

    @Override
    public Integer isExist(Wrapper<BFrameData> queryWrapper) {
        return frameDataMapper.isExist(queryWrapper);
    }
}