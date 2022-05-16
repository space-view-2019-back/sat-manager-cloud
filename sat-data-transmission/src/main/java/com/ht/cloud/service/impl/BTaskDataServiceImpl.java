package com.ht.cloud.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BTaskDataMapper;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.service.IBTaskDataService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.ServiceLogUtil;

import cn.hutool.core.util.ObjectUtil;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-03-24
 */
@Service
public class BTaskDataServiceImpl extends ServiceImpl<BTaskDataMapper, BTaskData> implements IBTaskDataService {

    @Autowired
    public RocketMQService rocketMQService;
    
    @Override
    public void updateTaskDataStatus(Long id,Long userId, TaskDataStatusEnum statusEnum) {
        updateTaskDataStatus(id,userId, statusEnum,statusEnum.getDesc());
    }

    @Override
    public void updateTaskDataStatus(Long id,Long userId, TaskDataStatusEnum statusEnum,String desc) {
        lambdaUpdate().set(BTaskData::getUpdateTime, LocalDateTime.now())
                      .set(BTaskData::getStatus, statusEnum)
                      .set(BTaskData::getStatusDesc, desc)
                      .eq(BTaskData::getId, id)
                      .update();
        sendOrderlyLog(id,userId);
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

    @Override
    public void removeTaskData(Long id) {
        lambdaUpdate().set(BTaskData::getIsDeleted, true)
                      .eq(BTaskData::getId, id)
                      .update();
    }

    @Override
    public void updateGroupId(Long id, Long groupId) {
        boolean isSuccess = lambdaUpdate().set(BTaskData::getGroupId, groupId).eq(BTaskData::getId, id)
            .ne(BTaskData::getGroupId, groupId).update();
        if (isSuccess) {
            lambdaUpdate().set(BTaskData::getGroupId, groupId).eq(BTaskData::getParentId, id).update();
        }
    }

}
