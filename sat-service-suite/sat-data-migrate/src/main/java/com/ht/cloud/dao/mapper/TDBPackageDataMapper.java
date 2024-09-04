package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import org.apache.ibatis.annotations.Param;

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
public interface TDBPackageDataMapper {
    void createChildTable(@Param("packageId") Long packageId, @Param("type") TelemetryTypeEnum type);

    void createSTable();

    long count(@Param("packageIds") Set<Long> packageIds);
}
