package com.ht.cloud.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BTaskDataMapper;
import com.ht.cloud.dto.TaskDataHandleDTO;
import com.ht.cloud.dto.TaskDataHandleTypeDTO;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.enums.TaskDataSubTypeEnum;
import com.ht.cloud.enums.TaskDataTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.service.feign.SatDataTransFeignService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
import com.ht.cloud.utils.CommonUtil;
import com.ht.cloud.utils.ServiceLogUtil;

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-03-22
 */
@Slf4j
@Service
public class BTaskDataServiceImpl extends ServiceImpl<BTaskDataMapper, BTaskData> implements IBTaskDataService {

    @Autowired
    private SatDataTransFeignService dataTransFeignService;
    
    @Autowired
    private SatTelemetryFeignService telemetryFeignService;
    
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;
    
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private BTaskDataMapper taskDataMapper;
    
    @Autowired
    public RocketMQService rocketMQService;

    @Override
    public IPage<BTaskData> listPaging(Page<BTaskData> page, LambdaQueryWrapper<BTaskData> wrapper) {
        return this.taskDataMapper.listPaging(page, wrapper);
    }


    @Override
    public CommonResponse<?> handleTaskData(BTaskData taskData,TaskDataHandleDTO handleInfo, TaskDataTypeEnum parentEnum) {
        switch (parentEnum) {
            case TELEMETRY_FRAME_FILE:
                return handleTelemetryFile(taskData, handleInfo);
            default:
                lambdaUpdate().set(BTaskData::getGroupId, handleInfo.getGroupId()).eq(BTaskData::getId, taskData.getId()).update();
                updateTaskDataStatus(taskData.getId(), handleInfo.getInsertUserId(), TaskDataStatusEnum.WAITING);
                return dataTransFeignService.manualHandle(handleInfo);
        }
    }
    
    public void updateTaskDataStatus(Long id,Long userId, TaskDataStatusEnum statusEnum,String desc) {
        lambdaUpdate().set(BTaskData::getUpdateTime, LocalDateTime.now())
                      .set(BTaskData::getStatus, statusEnum)
                      .set(BTaskData::getStatusDesc, desc)
                      .eq(BTaskData::getId, id)
                      .update();
        sendOrderlyLog(id,userId);
    }
    
    public void updateTaskDataStatus(Long id,Long userId, TaskDataStatusEnum statusEnum) {
        updateTaskDataStatus(id,userId, statusEnum,statusEnum.getDesc());
    }
    
    private void sendOrderlyLog(Long id,Long userId) {
        BTaskData data = getById(id);
        if(ObjectUtil.isNotEmpty(data)) {
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.DATA_TRANSMISSION_PARSE, data, id, data.getSatelliteId()); 
            if(ObjectUtil.isNotNull(userId)) {
                log.setOperateUserId(userId);
            }
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        }
    }
    
    private CommonResponse<?>  handleTelemetryFile(BTaskData taskData,TaskDataHandleDTO handleInfo) {
        BTelemetryPlan telPlan =   telemetryPlanService.getById(taskData.getTaskId());
        if(ObjectUtil.isEmpty(telPlan)) {
            log.error("{} 未匹配到圈次",taskData.getTaskId());
            return CommonResponse.error("未匹配到圈次");
        }
        FramePlayBackConfig config = new FramePlayBackConfig();
        config.setObsFilePath(taskData.getPath());
        config.setBucketName(taskData.getPathConfig());
        config.setSatelliteId(taskData.getSatelliteId());
        config.setTelemetryPlanId(telPlan.getId());
        
        List<TaskDataHandleTypeDTO> options = handleInfo.getHandleDetail().get(0).getOptions();
        config.setNeedPushByWebSocket(Boolean.valueOf(CommonUtil.getOptionVal(options, TaskDataSubTypeEnum.TELEMETRY_PUSH_WEBSOCKET)));
        config.setNeedHealthCheck(Boolean.valueOf(CommonUtil.getOptionVal(options, TaskDataSubTypeEnum.TELEMETRY_HEALTH_CHECK)));
        config.setNeedCorrectTime(Boolean.valueOf(CommonUtil.getOptionVal(options, TaskDataSubTypeEnum.TELEMETRY_CORRECT_TIMEL)));
        config.setInsertTime(LocalDateTimeUtil.parse(CommonUtil.getOptionVal(options, TaskDataSubTypeEnum.TELEMETRY_INSERT_TIME), "yyyy-MM-dd HH:mm:ss"));
        config.setInterval(Integer.valueOf(CommonUtil.getOptionVal(options, TaskDataSubTypeEnum.TELEMETRY_BACK_INTERVAL)));
        CachedThreadPoolSingleton.getInstance().execute(()->{
            telemetryFeignService.playBackObsDat(config); 
        });
        lambdaUpdate().set(BTaskData::getUpdateTime, LocalDateTime.now())
            .set(BTaskData::getStatus, TaskDataStatusEnum.HANDLE_SUCCESS)
            .set(BTaskData::getStatusDesc, TaskDataStatusEnum.HANDLE_SUCCESS.getDesc())
            .eq(BTaskData::getId, taskData.getId())
            .update();
            sendOrderlyLog(taskData.getId(), handleInfo.getInsertUserId());
        return CommonResponse.success();
    }
    
}
