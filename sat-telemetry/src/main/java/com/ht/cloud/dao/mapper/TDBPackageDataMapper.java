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

    /**
     * 字段完整（适用于一般查询）
     */
    List<BPackageData> query(
            @Param("packageIds") Long[] packageIds, @Param("isDelay") Boolean isDelay,
            @Param("satelliteStartTime") Long satelliteStartTime, @Param("satelliteEndTime") Long satelliteEndTime,
            @Param("insertStartTime") Long insertStartTime, @Param("insertEndTime") Long insertEndTime);

    /**
     * 字段不完整（适用于遥测参数解析）
     */
    List<BPackageData> queryForUnpacking(
            @Param("packageIds") Long[] packageIds, @Param("isDelay") Boolean isDelay,
            @Param("satelliteStartTime") Long satelliteStartTime, @Param("satelliteEndTime") Long satelliteEndTime,
            @Param("insertStartTime") Long insertStartTime, @Param("insertEndTime") Long insertEndTime);

    BPackageData queryLatest(Long packageId);
}
