package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.PlanInfosBO;
import com.ht.cloud.entity.BDataTransmissionTask;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface IBDataTransmissionTaskService extends IService<BDataTransmissionTask> {

    List<PlanInfosBO> queryInfo(long satId, long stationId, LocalDateTime scheduleStartTime, LocalDateTime scheduleEndTime);
}
