package com.ht.cloud.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TaskPlanDetailVo {
    
    /**
     * 指令类型
     */
    Integer insType;
    
    /**
     * 发送类型
     */
    Integer instructionSendType;
    
    /**
     * 自定义数据快
     */
    TaskPlanCustomBlockVo dataBlock;
    
    /**
     * 需要添加的指令id
     */
    Long  insId;
    
    /**
     * 圈次指令Id
     */
    Long  telemetryPlanInsId;
    
}
