package com.ht.cloud.service;

import com.ht.cloud.entity.BDataTransmissionFrameLog;
import com.ht.cloud.vo.DataTransFrameLog;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-11-12
 */
public interface IBDataTransmissionFrameLogService extends IService<BDataTransmissionFrameLog> {

    List<DataTransFrameLog> queryFrameLogSummary(Long dataTransmissionId,String codeList);

    List<BDataTransmissionFrameLog> queryErrorLogs(Long dataTransmissionId,String code,String filePath, int size);


}
