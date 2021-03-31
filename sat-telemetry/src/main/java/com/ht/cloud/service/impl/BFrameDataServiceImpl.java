package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BFrameDataMapper;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.service.IBFrameDataService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
@Slf4j
@Service
public class BFrameDataServiceImpl extends ServiceImpl<BFrameDataMapper, BFrameData> implements IBFrameDataService {

    @Autowired
    BFrameDataMapper frameDataMapper;

    @Override
    public void createSatelliteIdListPartitionTable(Long satelliteId) {
        try {
            frameDataMapper.createSatelliteIdListPartitionTable(satelliteId);
            log.info("创建表名为b_frame_data_" + satelliteId + "的分区");
        } catch (Exception e) {
            // log.error("ERROR：创建表名为b_param_data_" + satelliteId + "的分区失败！", e);
        }
    }
}
