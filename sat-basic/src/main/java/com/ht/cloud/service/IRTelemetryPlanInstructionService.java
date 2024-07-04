package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.ins.InsJoinParamDTO;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import com.ht.cloud.model.vo.ins.InstructionJoinVo;

import java.util.List;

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

    List<InstructionJoinVo> joinParam(InsJoinParamDTO query);

    void updateApplicationInfo(Long applicationId, String format);
}
