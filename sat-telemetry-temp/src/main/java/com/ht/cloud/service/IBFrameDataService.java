package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BFrameData;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
public interface IBFrameDataService extends IService<BFrameData> {
    /**
     * 创建卫星id list分区表
     */
    void createSatelliteIdListPartitionTable(Long satelliteId);
    
    List<BFrameData> exueteQuery(LambdaQueryChainWrapper<BFrameData> lambdaQuery);
    
    boolean save(BFrameData ety);
}
