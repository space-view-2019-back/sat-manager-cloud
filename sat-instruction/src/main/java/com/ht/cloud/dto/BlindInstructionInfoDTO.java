package com.ht.cloud.dto;

import com.ht.cloud.enums.InstructionTypeEnum;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class BlindInstructionInfoDTO {

    /**
     * 圈次ID
     */
    private Long telemetryPlanId;

    /**
     * 地面站ID
     */
    private Long stationId;

    /**
     * 卫星ID
     */
    @NotNull(message = "卫星ID必传")
    private Long satelliteId;
    /**
     * 指令ID
     */
    private String insInfo;

    /**
     * 数据块
     */
    private boolean isBlock = false;

}
