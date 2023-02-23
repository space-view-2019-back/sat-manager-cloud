package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import org.apache.ibatis.annotations.Delete;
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
public interface TDBParamDataMapper {
    void createSTable();

    void createChildTable(@Param("satelliteId") Long satelliteId, @Param("paramId") Long paramId);

    @Delete("DROP TABLE IF EXISTS b_param_data_${satelliteId}_${paramId}")
    void dropTable(@Param("satelliteId") Long satelliteId, @Param("paramId") Long paramId);
}
