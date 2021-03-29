package com.ht.cloud.service;

import com.ht.cloud.entity.BParamData;
import com.baomidou.mybatisplus.extension.service.IService;

import java.time.LocalDateTime;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface IBParamDataService extends IService<BParamData> {

    void createSatelliteIdListPartitionTable(Integer id);

    void createInsertTimeRangePartitionTable(Integer satelliteId);
}



