package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Update;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BParamData;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@DS("tdengine")
public interface BParamDataMapper extends BaseMapper<BParamData> {

    /**
     * 根据卫星id和参数id 实现实现b_param_data表分区
     *
     * @param satelliteId
     * @param paramId
     */
    @Update("create table if not exists b_param_data_#{satelliteId}_#{paramId} using b_param_data tags( #{satelliteId}, #{paramId})")
    Integer createSatelliteIdParamIdListPartitionTable(Long satelliteId, Long paramId);

    Integer queryException(Long satelliteId);
}
