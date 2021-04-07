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
    void createSatelliteIdListPartitionTable(Long satelliteId);

    void createInsertTimeRangePartitionTable(Long satelliteId, LocalDateTime startTime);


    void createInsertTimeRangePartitionTable(Long satelliteId, String tableInfo, String beginRangeStr, String endRangeStr);

    void createSatelliteIdParamIdListPartitionTable(Long satelliteId, Long paramId);
}
