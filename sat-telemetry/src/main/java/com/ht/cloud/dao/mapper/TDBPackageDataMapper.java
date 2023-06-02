package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BPackageData;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2023-06-01
 */
@DS("tdMaster")
public interface TDBPackageDataMapper {

    List<BPackageData> queryBySatelliteTime(
            @Param("satelliteId") Long satelliteId,
            @Param("packageIds") Long[] packageIds, @Param("isDelay") Boolean isDelay,
            @Param("satelliteStartTime") Long satelliteStartTime, @Param("satelliteEndTime") Long satelliteEndTime);

    List<BPackageData> queryByInsertTime(
            @Param("satelliteId") Long satelliteId,
            @Param("packageIds") Long[] packageIds, @Param("isDelay") Boolean isDelay,
            @Param("satelliteStartTime") Long satelliteStartTime, @Param("satelliteEndTime") Long satelliteEndTime,
            @Param("insertStartTime") Long insertStartTime, @Param("insertEndTime") Long insertEndTime);

}
