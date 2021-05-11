package com.ht.cloud.dao.mapper;

import com.ht.cloud.bo.RUserParamBO;
import com.ht.cloud.entity.RUserParam;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface RUserParamMapper extends BaseMapper<RUserParam> {

    List<RUserParamBO> querySubscribeInfo(Long userId,Long satelliteId);
}
