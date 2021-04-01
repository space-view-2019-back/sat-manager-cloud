package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BFrameData;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
public interface BFrameDataMapper extends BaseMapper<BFrameData> {

    void createSatelliteIdListPartitionTable(Long satelliteId);
}
