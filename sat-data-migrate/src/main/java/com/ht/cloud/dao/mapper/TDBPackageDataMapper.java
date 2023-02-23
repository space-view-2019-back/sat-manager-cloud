package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BPackageData;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2023-02-19
 */
@DS("tdMaster")
public interface TDBPackageDataMapper extends BaseMapper<BPackageData> {
    void createSTable();

    void createChildTable(@Param("satelliteId") Long satelliteId, @Param("packageId") Long packageId);

    @Delete("DROP TABLE IF EXISTS b_package_data_${satelliteId}_${packageId}")
    void dropTable(@Param("satelliteId") Long satelliteId, @Param("packageId") Long packageId);
}
