package com.ht.cloud.model.vo.ef;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import com.ht.cloud.model.enums.InstructionStatusEnum;
import com.ht.cloud.utils.CollectionUtil;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Comparator;
import java.util.List;

@Data
@NoArgsConstructor
public class AppSendResultVo {

    /**
     * 申请ID，8511 填写,用于回调申请结果通知给8511
     */
    private Long applicationId;

    /**
     * 发送详情
     */

    private AppSendResultDetailVo sendDetail;

    public AppSendResultVo(Long applicationId) {
        this.applicationId = applicationId;
    }

    public static AppSendResultVo makeResult(Long applicationId, List<RTelemetryPlanInstruction> planInstructionList) {
        AppSendResultVo resultVo = new AppSendResultVo(applicationId);
        if (CollectionUtil.isNotEmpty(planInstructionList)) {
            int successStatus = InstructionStatusEnum.SEND_SUCCESS.getStatus();
            long errorCount = planInstructionList.stream().filter(item -> !item.getSendStatus().equals(successStatus)).count();
            RTelemetryPlanInstruction telemetryPlanInstruction = planInstructionList.get(planInstructionList.size() - 1);
            if (errorCount > 0) {
                telemetryPlanInstruction = planInstructionList.stream().filter(item -> ObjectUtil.isNotNull(item.getUpdateTime())).sorted(Comparator.comparing(RTelemetryPlanInstruction::getUpdateTime).reversed())
                        .findFirst().get();
            }
            resultVo.setSendDetail(AppSendResultDetailVo.makeResult(telemetryPlanInstruction));
        }
        return resultVo;
    }
}