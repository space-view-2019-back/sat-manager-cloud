package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SInstructionUpdateLogMapper;
import com.ht.cloud.model.entity.SInstructionUpdateLog;
import com.ht.cloud.model.enums.OperateTypeEnum;
import com.ht.cloud.service.ISInstructionUpdateLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wang
 * @since 2023-03-02
 */
@Service
public class SInstructionUpdateLogServiceImpl extends ServiceImpl<SInstructionUpdateLogMapper, SInstructionUpdateLog> implements ISInstructionUpdateLogService {

    @Autowired
    private SInstructionUpdateLogMapper instructionUpdateLogMapper;


    @Override
    public List<SInstructionUpdateLog> getLastLogList(List<Long> updateIdList) {
        return instructionUpdateLogMapper.getLastLogList(updateIdList,null);
    }

    @Override
    public List<SInstructionUpdateLog> getLastLogList(List<Long> updateIdList, OperateTypeEnum operateType) {
        return instructionUpdateLogMapper.getLastLogList(updateIdList,operateType.getType());
    }
}
