package com.ht.cloud.service.impl;

import com.ht.cloud.dao.mapper.TDBFrameDataMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.service.ITDBFrameDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-28
 */
@Service
public class TDBFrameDataServiceImpl implements ITDBFrameDataService {
    @Autowired
    private TDBFrameDataMapper frameDataMapper;

    @Override
    public void save(BFrameData frameData) {
        this.frameDataMapper.save(frameData);
    }

}
