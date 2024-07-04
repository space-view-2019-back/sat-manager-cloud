package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionStatusEnum {

    /**
     * 0-等待处理
     * 12-前判中 13-前判通过
     * 21-等待发送 22-发送中 23-发送成功 24-发送失败
     * 31-等待后判 32-后判中 33-后判成功 34-后判失败
     * 41-上注成功
     * 51-终止发送
     * 52-移除
     * 53 跳过发送
     */
    HANDLE_WAITING(0, 1),
    PREJUDGE_GOING(12, 1),
    PREJUDGE_SUCCESS(13, 1),
    PREJUDGE_WRONG(14, 1),
    SEND_WAITING(21, 2),
    SEND_SUCCESS(23, 2),
    SEND_ERROR(24, 2),
    AFTERJUDGE_WAITING(31, 2),
    AFTERJUDGE_GOING(32, 2),
    AFTERJUDGE_ERROR(34, 2),
    HANDLE_SUCCESS(41, 3),
    STOP_SEND(51, 0),
    REMOVE(52, 0),
    SKIP_SEND(53, 0);

    private Integer status;

    /**
     * 消息类型【
     * 1.指令未发送
     * 2.指令发送失败
     * 3.指令发送成功
     * 】
     */
    private Integer efStatus;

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
