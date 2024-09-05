package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import org.apache.ibatis.annotations.Param;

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
    void createChildTable(@Param("satelliteId") Long satelliteId, @Param("type") TelemetryTypeEnum type);

    void createSTable();

    void dropTables(@Param("satelliteId") Long satelliteId, @Param("type") byte type);
}
