package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public enum InstructionTypeEnum {
	
    DIRECT_INSTRUCTION(1, "直接指令"),

    INDIRECT_INSTRUCTION(2, "间接指令"),

    PROGRAM_CONTROL_INSTRUCTION_BLOCK(3, "程控指令块"),

    PROGRAM_CONTROL_DATA_BLOCK(4, "程控数据块");

    @EnumValue
    @JsonValue
    private Integer type;

    private String desc;

    @JsonCreator
    public static InstructionTypeEnum getEnum(Integer type) {
    	InstructionTypeEnum[] enums = InstructionTypeEnum.values();
        for (InstructionTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }

    public static boolean checkExcelType(String desc) {
        return PROGRAM_CONTROL_INSTRUCTION_BLOCK.getDesc().equals(desc)
                || INDIRECT_INSTRUCTION.getDesc().equals(desc)
                || PROGRAM_CONTROL_DATA_BLOCK.getDesc().equals(desc);
    }

    public static InstructionTypeEnum getEnum(String desc) {
        InstructionTypeEnum[] enums = InstructionTypeEnum.values();
        for (InstructionTypeEnum temp : enums) {
            if (temp.getDesc().equals(desc)) {
                return temp;
            }
        }
        return null;
    }
}
