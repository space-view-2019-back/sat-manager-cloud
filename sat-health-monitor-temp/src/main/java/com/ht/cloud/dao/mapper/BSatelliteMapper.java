package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BSatellite;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-01
 */
@DS("pgtest")
public interface BSatelliteMapper extends BaseMapper<BSatellite> {

}
