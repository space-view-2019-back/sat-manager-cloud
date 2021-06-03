package com.ht.cloud.service;

import com.ht.cloud.entity.BParamData;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface IBParamDataService extends IService<BParamData> {

    void createSatelliteIdListPartitionTable(Long satelliteId);

    void createInsertTimeRangePartitionTable(Long satelliteId);

    void createSatelliteIdParamIdListPartitionTable(Long satelliteId,Long paramId );

    Integer queryException(Long satelliteId);
}



