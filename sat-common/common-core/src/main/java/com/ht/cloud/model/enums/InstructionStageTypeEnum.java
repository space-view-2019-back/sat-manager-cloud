package com.ht.cloud.model.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionStageTypeEnum {
    BEFOR_JUDGE(1, "前判"),
    AFTER_JUDGE(2, "后判"),
    COMMON_BEFOR_JUDGE(3, "公共前判"),
    COMMON_AFTER_JUDGE(4, "公共后判");

    private Integer stageType;
    private String description;


    @JsonCreator
    public static InstructionStageTypeEnum getEnum(Integer stageType) {
        InstructionStageTypeEnum[] enums = InstructionStageTypeEnum.values();
        for (InstructionStageTypeEnum temp : enums) {
            if (temp.getStageType().equals(stageType)) {
                return temp;
            }
        }
        return null;
    }

}
