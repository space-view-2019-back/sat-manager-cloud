package com.ht.cloud.service;

import com.ht.cloud.bo.RStationDetailBO;
import com.ht.cloud.entity.RStationDetail;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
public interface IRStationDetailService extends IService<RStationDetail> {

    List<RStationDetailBO> selectStationBySatIdAndFunction(Long satelliteId, String function);
}
