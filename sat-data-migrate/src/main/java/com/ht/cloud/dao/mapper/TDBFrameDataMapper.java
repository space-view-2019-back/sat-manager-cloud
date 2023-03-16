package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BFrameData;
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
public interface TDBFrameDataMapper {

    void save(BFrameData frameData);

    void createChildTable(@Param("satelliteId") Long satelliteId);

    void createSTable();

    @Delete("DROP TABLE IF EXISTS b_frame_data_${satelliteId}")
    void dropTable(@Param("satelliteId") Long satelliteId);

}
