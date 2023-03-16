package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParamData;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-24
 */
@DS("pgnew")
public interface PGBPackageDataMapper extends BaseMapper<BPackageData> {

}
