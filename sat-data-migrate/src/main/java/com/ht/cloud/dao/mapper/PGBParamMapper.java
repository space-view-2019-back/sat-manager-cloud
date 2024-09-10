package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BParam;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@DS("pgnew")
public interface PGBParamMapper extends BaseMapper<BParam> {

    void dropRoleParam(@Param("satelliteId") Long satelliteId);

    void dropUserParam(@Param("satelliteId") Long satelliteId);
}
