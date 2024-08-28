package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BVoyageGpsData;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@DS("ais-db")
public interface BVoyageGpsDataMapper extends BaseMapper<BVoyageGpsData> {

}
