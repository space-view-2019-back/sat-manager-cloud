package com.ht.cloud.dao.mapper;

import com.ht.cloud.bo.RStationDetailBO;
import com.ht.cloud.entity.RStationDetail;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
public interface RStationDetailMapper extends BaseMapper<RStationDetail> {

    List<RStationDetailBO> selectStationBySatIdAndFunction(Long satelliteId, String function);
}
