package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BParamData;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
public interface IBParamDataService extends IService<BParamData> {

    void createSatelliteIdListPartitionTable(Long satelliteId);


    void createSatelliteIdParamIdListPartitionTable(Long satelliteId, Long paramId);

}
