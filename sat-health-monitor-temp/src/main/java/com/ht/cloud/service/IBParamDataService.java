package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BParamData;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface IBParamDataService extends IService<BParamData> {

    Integer createSatelliteIdParamIdListPartitionTable(Long satelliteId,Long paramId );
    
    boolean saveBatch(List<BParamData> entityList);

    //##待优化
    Integer queryException(Long satelliteId);
}



