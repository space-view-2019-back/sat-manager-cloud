package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.ins.QueryMyApplyInsDTO;
import com.ht.cloud.model.entity.SInstructionUpdateLog;
import com.ht.cloud.model.enums.OperateTypeEnum;
import com.ht.cloud.model.vo.ins.InstructionApplyLog;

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

    List<SInstructionUpdateLog> getLastVersionList(List<Long> versionIdList);

    Page<InstructionApplyLog> myApplyList(QueryMyApplyInsDTO query);

    List<InstructionApplyLog> lastApplyList(List<Long> versionIdList);
}
