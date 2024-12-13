package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.model.entity.BFrameData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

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
    List<BFrameData> query(
            @Param("satelliteId") Long satelliteId,
            @Param("taskId") Long taskId,
            @Param("types") TelemetryTypeEnum[] types,
            @Param("startSatelliteTime") Long startSatelliteTime,
            @Param("endSatelliteTime") Long endSatelliteTime,
            @Param("startInsertTime") Long startInsertTime,
            @Param("endInsertTime") Long endInsertTime);

    List<BFrameData> queryByCost(@Param("satelliteId") Long satelliteId,
                                 @Param("taskIds") Set<Long> taskIds,
                                 @Param("type") TelemetryTypeEnum telemetryTypeEnum,
                                 @Param("startTime") Long startTime,
                                 @Param("endTime") Long endTime);

    BFrameData queryLatest(
            @Param("satelliteId") Long satelliteId,
            @Param("types") TelemetryTypeEnum[] types,
            @Param("t0") Long t0);

    void createChildTable(@Param("satelliteId") Long satelliteId, @Param("type") TelemetryTypeEnum type);

    void createSTable();

    void dropTables(@Param("satelliteId") Long satelliteId, @Param("type") byte type);
}
