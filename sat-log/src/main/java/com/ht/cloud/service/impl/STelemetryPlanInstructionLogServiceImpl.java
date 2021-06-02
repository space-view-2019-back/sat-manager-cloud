package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.dao.mapper.STelemetryPlanInstructionLogMapper;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.vo.QueryServiceLogVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
@Service
public class STelemetryPlanInstructionLogServiceImpl extends ServiceImpl<STelemetryPlanInstructionLogMapper, STelemetryPlanInstructionLog> implements ISTelemetryPlanInstructionLogService {

    @Autowired
    private STelemetryPlanInstructionLogMapper telemetryPlanInstructionLogMapper;


    @Override
    public List<TelemetryInstructionBO> queryTelInsLog( Page<TelemetryInstructionBO>page, QueryServiceLogVo query) {
        return telemetryPlanInstructionLogMapper.queryTelInsLog(page,query);
    }
}
