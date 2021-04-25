package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.ht.cloud.entity.BFrameData;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface BFrameDataMapper extends BaseMapper<BFrameData> {
    void createSatelliteIdListPartitionTable(Long satelliteId);

    void createInsertTimeRangePartitionTable(Long satelliteId, String tableInfo, String startTime, String endTime);

    @Select("select 1 from b_frame_data ${ew.customSqlSegment}")
    Integer isExist(@Param(Constants.WRAPPER) Wrapper<BFrameData> wrapper);
}
