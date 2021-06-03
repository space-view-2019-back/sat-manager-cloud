package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BParamData;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.time.LocalDateTime;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface BParamDataMapper extends BaseMapper<BParamData> {
    /**
     * 根据卫星ID实现b_param_data表分区
     *
     * @param satelliteId
     */
    void createSatelliteIdListPartitionTable(Long satelliteId);

    /**
     * 根据卫星id和参数id 实现实现b_param_data表分区
     *
     * @param satelliteId
     * @param paramId
     */
    void createSatelliteIdParamIdListPartitionTable(Long satelliteId, Long paramId);

    Integer queryException(Long satelliteId);
}
