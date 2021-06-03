package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BDataTransmissionTask;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-12-14
 */
public interface IBDataTransmissionTaskService extends IService<BDataTransmissionTask> {

    IPage<BDataTransmissionTask> listWithDetailPaging(Page<BDataTransmissionTask> page, LambdaQueryWrapper<BDataTransmissionTask> wrapper);

    List<BDataTransmissionTask> queryDataTelemetryPlan(Wrapper<BDataTransmissionTask> wrapper);
    
    List<BDataTransmissionTask> queryDataTelemetryPlanPass(Wrapper<BDataTransmissionTask> wrapper);

    IPage<BDataTransmissionTask> queryDataTelemetryPlanPaging(Page<BDataTransmissionTask> page, LambdaQueryWrapper<BDataTransmissionTask> wrapper);
}
