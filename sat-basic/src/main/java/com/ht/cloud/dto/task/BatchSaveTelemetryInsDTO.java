package com.ht.cloud.dto.task;

import com.ht.cloud.entity.RTelemetryPlanInstruction;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class BatchSaveTelemetryInsDTO {

    @NotNull(message = "圈次ID必填")
    private Long TelemetryPlanId;

    @NotEmpty(message = "圈次指令必填")
    private List<RTelemetryPlanInstruction> instructionList;
}
