package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionStatusEnum {
    HANDLE_WAITING(0),
    PREJUDGE_GOING(12),
    PREJUDGE_SUCCESS(13),
    PREJUDGE_WRONG(14),
    SEND_WAITING(21),
    SEND_SUCCESS(23),
    SEND_ERROR(24),
    AFTERJUDGE_WAITING(31),
    AFTERJUDGE_GOING(32),
    AFTERJUDGE_ERROR(34),
    HANDLE_SUCCESS(41),
    STOP_SEND(51),
    REMOVE(52),
    SKIP_SEND(53);

    private Integer status;
    
    public static InstructionStatusEnum getEnum(Integer status) {
    	InstructionStatusEnum[] enums = InstructionStatusEnum.values();
        for (InstructionStatusEnum temp : enums) {
            if (temp.getStatus().equals(status)) {
                return temp;
            }
        }
        return null;
    }
    
}
