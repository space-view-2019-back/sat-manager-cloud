package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BParam;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface BParamMapper extends BaseMapper<BParam> {

    List<BParam> selectBySatelliteId(Long id);
}
