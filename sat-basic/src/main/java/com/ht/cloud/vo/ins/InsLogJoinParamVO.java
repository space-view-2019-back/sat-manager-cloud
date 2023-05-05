package com.ht.cloud.vo.ins;

import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InsLogJoinParamVO {

    /**
     * 指令日志
     */
    @Builder.Default
    private List<RTelemetryPlanInstruction> logList = new ArrayList<>();

    /**
     * 键值List
     */
    @Builder.Default
    private List<ColumnGroup> columnList = new ArrayList<>();

}
