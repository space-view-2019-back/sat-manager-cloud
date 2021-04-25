package com.ht.cloud.service;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BFrameData;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface IBFrameDataService extends IService<BFrameData> {
    /**
     * 插入记录到分区，若分区不存在自动创建分区（调用此方法前提条件为已有对应卫星id的list分区表）
     */
    boolean saveIntoPartitionIfNotExist(BFrameData entity);

    /**
     * 创建卫星id list分区表
     */
    void createSatelliteIdListPartitionTable(Long satelliteId);

    /**
     * 创建卫星id list分区表下的insert_time 子range分区表
     */
    void createInsertTimeRangePartitionTable(Long satelliteId, LocalDateTime startTime);

    /**
     * 获取BFrameData是否存在的优化方式
     */
    Integer isExist(Wrapper<BFrameData> queryWrapper);
}