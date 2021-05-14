package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionTypeEnum {
	
    DIRECT_INSTRUCTION(1, "直接指令"),
    INDIRECT_INSTRUCTION(2, "间接指令"),
    PROGRAM_CONTROL_INSTRUCTION_BLOCK(3, "程控指令块"),
    PROGRAM_CONTROL_DATA_BLOCK(4, "程控数据块");

    private Integer type;
    private String desc;
    
    public static InstructionTypeEnum getEnum(Integer type) {
    	InstructionTypeEnum[] enums = InstructionTypeEnum.values();
        for (InstructionTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }

}
