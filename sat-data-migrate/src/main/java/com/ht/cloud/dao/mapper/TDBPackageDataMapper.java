package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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

    @Update("CREATE TABLE IF NOT EXISTS" +
            "            b_package_data_${satelliteId}_${packageId}" +
            "        USING b_package_data" +
            "        TAGS (${satelliteId}, ${packageId})")
    void createChildTable(@Param("satelliteId") Long satelliteId,@Param("packageId") Long packageId);

    @Delete("DROP TABLE IF EXISTS b_package_data_${satelliteId}_${satelliteId}")
    void dropTable(@Param("satelliteId") Long satelliteId,@Param("packageId") Long packageId);

    @Select("CREATE STABLE b_package_data (satellite_time timestamp,package_data nchar(1024), delay_flag bool,valid_flag bool, insert_time timestamp,task_id bigint) tags(satellite_id bigint,package_id bigint)")
    void createSTable();

}
