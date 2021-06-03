package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BParamData;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.service.IBParamDataService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Service
public class BParamDataServiceImpl extends ServiceImpl<BParamDataMapper, BParamData> implements IBParamDataService {

    @Autowired
    private BParamDataMapper bParamDataMapper;

    @Override
    public void createSatelliteIdListPartitionTable(Long satelliteId) {
        try {
            bParamDataMapper.createSatelliteIdListPartitionTable(satelliteId);
            log.debug("创建表名为b_param_data_" + satelliteId + "的分区");
        } catch (Exception e) {
            log.error("ERROR：创建表名为b_param_data_" + satelliteId + "的分区失败！", e);
        }
    }

    /**
     * 根据时间建立分区
     * @param satelliteId
     */
    @Override
    public void createInsertTimeRangePartitionTable(Long satelliteId) {
        bParamDataMapper.createSatelliteIdListPartitionTable(satelliteId);
    }

    /**
     * 根据卫星id和参数id建立数据库分区
     * @param satelliteId
     * @param paramId
     */
    @Override
    public void createSatelliteIdParamIdListPartitionTable(Long satelliteId,Long paramId ) {
        bParamDataMapper.createSatelliteIdParamIdListPartitionTable(satelliteId,paramId);
    }

    @Override
    public Integer queryException(Long satelliteId) {
        return bParamDataMapper.queryException(satelliteId);
    }
}
