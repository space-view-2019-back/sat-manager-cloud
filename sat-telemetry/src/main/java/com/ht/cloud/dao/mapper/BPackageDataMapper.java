package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.dto.CountPackageData;
import com.ht.cloud.entity.BPackageData;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2023-03-17
 */
@DS("tdMaster")
public interface BPackageDataMapper extends BaseMapper<BPackageData> {

    List<BPackageData> getPackageList(
                       @Param("satelliteId") Long satelliteId,
                       @Param("packageIdSet") Set<Long> packageIdSet,
                       @Param("delayFlag") Boolean delayFlag,
                       @Param("satelliteStartTime") Long satelliteStartTime,
                       @Param("satelliteEndTime") Long satelliteEndTime,
                       @Param("insertTimeStart") Long insertTimeStart,
                       @Param("insertTimeEnd") Long insertTimeEnd);

    List<CountPackageData> getPackageListLength(
            @Param("satelliteId") Long satelliteId,
            @Param("packageIdSet") Set<Long> packageIdSet,
            @Param("delayFlag") Boolean delayFlag,
            @Param("satelliteStartTime") Long satelliteStartTime,
            @Param("satelliteEndTime") Long satelliteEndTime,
            @Param("insertTimeStart") Long insertTimeStart,
            @Param("insertTimeEnd") Long insertTimeEnd);
}
