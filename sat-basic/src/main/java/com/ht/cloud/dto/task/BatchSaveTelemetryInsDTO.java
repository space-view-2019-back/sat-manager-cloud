package com.ht.cloud.dto.task;

import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.RUserSubscribeGroup;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

@Data
@NoArgsConstructor
public class BatchSaveTelemetryInsDTO {

    @NotNull(message = "圈次ID必填")
    private Long TelemetryPlanId;

    @NotEmpty(message = "圈次指令必填")
    private List<RTelemetryPlanInstruction> instructionList;
}
