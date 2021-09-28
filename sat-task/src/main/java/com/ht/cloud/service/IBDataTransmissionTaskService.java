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
 * @since 2021-08-31
 */
public interface IBDataTransmissionTaskService extends IService<BDataTransmissionTask> {

    /**
     * 数传任务分页展示
     *
     * @param page    分页条件
     * @param wrapper 查询条件
     */
    IPage<BDataTransmissionTask> listPaging(Page<BDataTransmissionTask> page, LambdaQueryWrapper<BDataTransmissionTask> wrapper);

    List<BDataTransmissionTask> queryTelemetryPlan(Wrapper<BDataTransmissionTask> queryWrapper);

    void batchInsert(List<BDataTransmissionTask> dataList);
}
