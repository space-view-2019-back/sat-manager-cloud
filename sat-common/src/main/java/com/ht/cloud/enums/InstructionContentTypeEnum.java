package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionContentTypeEnum {
    DATA_TRANSMISSION_INSTRUCTION(1, "数传指令");

    private Integer status;
    private String description;
}
