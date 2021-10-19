package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.vo.StationVo;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-03-26
 */
public interface IBStationService extends IService<BStation> {

    List<StationVo> list(Long satelliteId);

    Long getStationId(Long telemetryPlanId);
    
    Long getStationId(String bitMark);

    Long getTelemetryPlanId(Long satelliteId);
    
    BStation getStationByCache(String bitMark);
    
    String getSendDirectlyUser();

}
