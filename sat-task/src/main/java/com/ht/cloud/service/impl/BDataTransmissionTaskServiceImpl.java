package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BDataTransmissionTaskMapper;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.service.IBDataTransmissionTaskService;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-31
 */
@Service
public class BDataTransmissionTaskServiceImpl extends ServiceImpl<BDataTransmissionTaskMapper, BDataTransmissionTask> implements IBDataTransmissionTaskService {

    @Autowired
    private BDataTransmissionTaskMapper dataTransmissionTaskMapper;

    @Override
    public IPage<BDataTransmissionTask> listPaging(Page<BDataTransmissionTask> page, LambdaQueryWrapper<BDataTransmissionTask> wrapper) {
        return this.dataTransmissionTaskMapper.listPaging(page, wrapper);
    }
    
    @Override
    public List<BDataTransmissionTask> queryTelemetryPlan(Wrapper<BDataTransmissionTask> queryWrapper) {
         return dataTransmissionTaskMapper.queryTelemetryPlan(queryWrapper);
    }

    @Override
    public void batchInsert(List<BDataTransmissionTask> dataList) {
        dataTransmissionTaskMapper.batchInsert(dataList);
    }
}
