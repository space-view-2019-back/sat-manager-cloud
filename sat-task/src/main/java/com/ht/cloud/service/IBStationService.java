package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.vo.StationDetailInfoVo;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-03-26
 */
public interface IBStationService extends IService<BStation> {

	List<StationDetailInfoVo> getStationDetailInfo(Long stationId);

    BStation getStation(Long id);
}
