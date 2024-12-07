package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.model.entity.BPackageData;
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
 * @since 2023-06-01
 */
@DS("tdMaster")
public interface TDBPackageDataMapper {

    /**
     * 字段完整（适用于一般查询）
     */
    List<BPackageData> query(
            @Param("packageIds") Long[] packageIds, @Param("types") TelemetryTypeEnum[] types,
            @Param("satelliteStartTime") Long satelliteStartTime, @Param("satelliteEndTime") Long satelliteEndTime,
            @Param("insertStartTime") Long insertStartTime, @Param("insertEndTime") Long insertEndTime);

    void createChildTable(@Param("packageId") Long packageId, @Param("type") TelemetryTypeEnum type);

    void createSTable();

    long count(@Param("packageIds") Set<Long> packageIds);

}
