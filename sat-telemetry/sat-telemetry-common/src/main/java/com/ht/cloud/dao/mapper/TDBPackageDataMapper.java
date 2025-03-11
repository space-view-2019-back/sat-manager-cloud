package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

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

    /* TODO：后续从varchar改为varbinary后使用这个 */
    // @Update("CREATE STABLE IF NOT EXISTS b_package_data (" +
    //         "satellite_time TIMESTAMP, " +
    //         "insert_time TIMESTAMP, " +
    //         "data VARBINARY(512)" +
    //         ") TAGS (package_id BIGINT, type TINYINT)")
    // void createSTable();

    /* TODO：后续从varchar改为varbinary后删除 */
    @Update("""
            CREATE STABLE IF NOT EXISTS b_package_data (
                satellite_time TIMESTAMP,
                data BINARY(500),
                valid BOOL,
                insert_time TIMESTAMP
            ) TAGS (package_id BIGINT, type TINYINT)
            """)
    void createSTable();

    @Update("CREATE TABLE IF NOT EXISTS b_package_data_${packageId}_${type.type} " +
            "USING b_package_data " +
            "TAGS (#{packageId}, #{type})")
    void createChildTable(@Param("packageId") Long packageId, @Param("type") TelemetryTypeEnum type);

    long count(@Param("packageIds") Set<Long> packageIds);

    @Update("CREATE INDEX type_b_package_data ON b_package_data (type)")
    void createTypeIndex();
}
