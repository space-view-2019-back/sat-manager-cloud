package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BFrameData;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-26
 */
@DS("tdMaster")
public interface TDBFrameDataMapper {
    List<BFrameData> queryBySatelliteTime(
            @Param("satelliteId") Long satelliteId,
            @Param("satelliteStartTime") Long startTime,
            @Param("satelliteEndTime") Long endTime);

    List<BFrameData> queryByInsertTime(
            @Param("satelliteId") Long satelliteId,
            @Param("taskId") Long taskId,
            @Param("satelliteStartTime") Long startTime,
            @Param("satelliteEndTime") Long endTime,
            @Param("insertStartTime") Long insertStartTime,
            @Param("insertEndTime") Long insertEndTime);

    BFrameData queryLast(@Param("satelliteId") Long satelliteId);
}
