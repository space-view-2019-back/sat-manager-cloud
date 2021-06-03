package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BDataTransmissionTaskMapper;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.service.IBDataTransmissionTaskService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-12-14
 */
@Service
public class BDataTransmissionTaskServiceImpl extends ServiceImpl<BDataTransmissionTaskMapper, BDataTransmissionTask> implements IBDataTransmissionTaskService {
    @Autowired
    BDataTransmissionTaskMapper dataTransmissionTaskMapper;

    @Override
    public IPage<BDataTransmissionTask> listWithDetailPaging(Page<BDataTransmissionTask> page, LambdaQueryWrapper<BDataTransmissionTask> wrapper) {
        return dataTransmissionTaskMapper.listWithDetailPaging(page,wrapper);
    }

    @Override
    public List<BDataTransmissionTask> queryDataTelemetryPlan(Wrapper<BDataTransmissionTask> wrapper) {
         return dataTransmissionTaskMapper.queryDataTelemetryPlan(wrapper);
    }
    
    @Override
    public IPage<BDataTransmissionTask> queryDataTelemetryPlanPaging(Page<BDataTransmissionTask> page, LambdaQueryWrapper<BDataTransmissionTask> wrapper) {
        return dataTransmissionTaskMapper.queryDataTelemetryPlanPaging(page,wrapper);
    }
    
    @Override
    public List<BDataTransmissionTask> queryDataTelemetryPlanPass(Wrapper<BDataTransmissionTask> wrapper) {
         return dataTransmissionTaskMapper.queryDataTelemetryPlanPass(wrapper);
    }
}
