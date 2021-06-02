package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.vo.QueryServiceLogVo;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface STelemetryPlanInstructionLogMapper extends BaseMapper<STelemetryPlanInstructionLog> {

    List<TelemetryInstructionBO> queryTelInsLog( Page<TelemetryInstructionBO>page,  @Param("query")QueryServiceLogVo query);
}
