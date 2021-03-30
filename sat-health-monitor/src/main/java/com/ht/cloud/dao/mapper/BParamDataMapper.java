package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BParamData;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.time.LocalDateTime;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface BParamDataMapper extends BaseMapper<BParamData> {
    void createSatelliteIdListPartitionTable(Integer satelliteId);

    void createInsertTimeRangePartitionTable(Integer satelliteId, LocalDateTime startTime);


    void createInsertTimeRangePartitionTable(Integer satelliteId, String tableInfo, String beginRangeStr, String endRangeStr);
}
