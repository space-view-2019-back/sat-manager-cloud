package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.ht.cloud.constant.SystemGlobalConstant;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionStatusEnum {

    HANDLE_WAITING(0,"等待处理",InstructionHandleResultEnum.WAIT, SystemGlobalConstant.EMPTY),
    PREJUDGE_GOING(12,"前判中",InstructionHandleResultEnum.WAIT,SystemGlobalConstant.BEFORE_JUDGE),
    PREJUDGE_SUCCESS(13,"前判成功",InstructionHandleResultEnum.SUCCESS,SystemGlobalConstant.BEFORE_JUDGE),
    PREJUDGE_WRONG(14,"前判失败",InstructionHandleResultEnum.FAIL,SystemGlobalConstant.BEFORE_JUDGE),
    SEND_WAITING(21,"发送中",InstructionHandleResultEnum.WAIT,SystemGlobalConstant.SEND_STATION),
    SEND_SUCCESS(23,"发送成功",InstructionHandleResultEnum.SUCCESS,SystemGlobalConstant.SEND_STATION),
    SEND_ERROR(24,"发送失败",InstructionHandleResultEnum.FAIL,SystemGlobalConstant.SEND_STATION),
    AFTERJUDGE_WAITING(31,"后判中",InstructionHandleResultEnum.WAIT,SystemGlobalConstant.AFTER_JUDGE),
    AFTERJUDGE_GOING(32,"后判成功",InstructionHandleResultEnum.SUCCESS,SystemGlobalConstant.AFTER_JUDGE),
    AFTERJUDGE_ERROR(34,"后判失败",InstructionHandleResultEnum.FAIL,SystemGlobalConstant.AFTER_JUDGE),
    HANDLE_SUCCESS(41,"处理成功",InstructionHandleResultEnum.SUCCESS, SystemGlobalConstant.EMPTY),
    STOP_SEND(51,"中止",InstructionHandleResultEnum.FAIL, SystemGlobalConstant.EMPTY),
    REMOVE(52,"移除",InstructionHandleResultEnum.FAIL, SystemGlobalConstant.EMPTY),
    SKIP_SEND(53,"跳过",InstructionHandleResultEnum.SKIP, SystemGlobalConstant.EMPTY);

    @EnumValue
    @JsonValue
    private Integer status;

    private String desc;

    private InstructionHandleResultEnum handleResult;

    private String handleType;

    @JsonCreator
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
