package com.ht.cloud.model.vo;

import com.ht.cloud.model.enums.InstructionTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TaskPlanDetailVO {

    /**
     * 指令类型
     */
    InstructionTypeEnum insType;

    /**
     * 发送类型
     */
    Integer instructionSendType;

    /**
     * 自定义数据快
     */
    TaskPlanCustomBlockVO dataBlock;

    /**
     * 需要添加的指令id
     */
    Long insId;

    /**
     * 圈次指令Id
     */
    Long telemetryPlanInsId;

}
