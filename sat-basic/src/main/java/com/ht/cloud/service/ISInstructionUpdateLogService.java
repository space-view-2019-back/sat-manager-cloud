package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SInstructionUpdateLog;
import com.ht.cloud.enums.OperateTypeEnum;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2023-03-02
 */
public interface ISInstructionUpdateLogService extends IService<SInstructionUpdateLog> {

    List<SInstructionUpdateLog> getLastLogList(List<Long> updateIdList);

    List<SInstructionUpdateLog> getLastLogList(List<Long> updateIdList, OperateTypeEnum operateType);
}
