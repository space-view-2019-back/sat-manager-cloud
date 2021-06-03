package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.vo.QueryServiceLogVo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface ISTelemetryPlanInstructionLogService extends IService<STelemetryPlanInstructionLog> {

    List<TelemetryInstructionBO> queryTelInsLog( Page<TelemetryInstructionBO>page, QueryServiceLogVo query);
}
