package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TemplateInstructionTypeEnum {
    FIXED_INSTRUCTION(1, "固定指定"),
    SELECTABLE_INSTRUCTION(2, "可选指令"),
    INPUT_INSTRUCTION(3, "用户入参指令");

    private Integer type;
    private String description;
}
