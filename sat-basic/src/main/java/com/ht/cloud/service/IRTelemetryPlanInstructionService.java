package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.dto.ins.InsJoinParamDTO;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import com.ht.cloud.model.vo.ins.InsLogJoinParamVO;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-01
 */
public interface IRTelemetryPlanInstructionService extends IService<RTelemetryPlanInstruction> {

    void updateUploadInstructionSort(Long satelliteId, Integer sort);

    CommonResponse<PageDTO<InsLogJoinParamVO>> joinParam(InsJoinParamDTO query);
}
