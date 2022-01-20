package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BParamData;
import org.apache.ibatis.annotations.Param;

import java.sql.Timestamp;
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
public interface TDBParamDataMapper {

    List<BParamData> queryBySatelliteTime(
            @Param("satelliteId") Long satelliteId,
            @Param("paramIds") Long[] paramIds,
            @Param("isDelay") Boolean isDelay,
            @Param("satelliteStartTime") String startTime,
            @Param("satelliteEndTime") String endTime);

    List<BParamData> queryByInsertTime(
            @Param("satelliteId") Long satelliteId,
            @Param("paramIds") Long[] paramIds,
            @Param("isDelay") Boolean isDelay,
            @Param("satelliteStartTime") String startTime,
            @Param("satelliteEndTime") String endTime,
            @Param("insertStartTime") String insertStartTime,
            @Param("insertEndTime") String insertEndTime);

    Timestamp getLast(@Param("satelliteId") Long satelliteId, @Param("paramId") Long paramId);
}
