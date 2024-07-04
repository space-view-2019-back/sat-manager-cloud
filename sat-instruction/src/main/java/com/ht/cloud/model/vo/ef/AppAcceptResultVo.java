package com.ht.cloud.model.vo.ef;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.entity.BInstructionApplication;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class AppAcceptResultVo {

    /**
     * 申请ID，8511 填写,用于回调申请结果通知给8511
     */
    private Long applicationId;

    /**
     * 上注任务接受情况
     * true 接受| false 拒绝
     */
    private Boolean accept;

    /**
     * 结果描述
     */
    private String description;

    public AppAcceptResultVo(Long applicationId, Boolean accept, String description) {
        this.applicationId = applicationId;
        this.accept = accept;
        this.description = description;
        if (ObjectUtil.isNull(accept)) {
            this.description = "正在处理";
        }
    }

    public static AppAcceptResultVo makeResult(BInstructionApplication instructionApplication) {
        return new AppAcceptResultVo(instructionApplication.getApplicationId(), instructionApplication.getAcceptStatus(), instructionApplication.getAcceptDesc());
    }
}