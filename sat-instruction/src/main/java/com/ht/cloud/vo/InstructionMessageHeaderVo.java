package com.ht.cloud.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import com.ht.cloud.enums.InstructionStatusEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionMessageHeaderVo extends InstructionMessageDetailVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 指令状态更新时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    private boolean isProcessing = false;

    private boolean isFinish = false;

    /**
     * 指令前后判日志
     */
    private Map<String, List<InstructionMessageDetailVo>> judgeLog;

    /**
     * 0-等待处理
     * 12-前判中 13-前判通过
     * 21-等待发送 22-发送中 23-发送成功 24-发送失败
     * 31-等待后判 32-后判中 33-后判成功 34-后判失败
     * 41-上注成功 51 中止
     */
    private Integer sendStatus;

    /**
     * 指令重新发送次数
     */
    private Integer resendCount;

    public InstructionMessageHeaderVo(Long id, String description, Integer sendStatus) {
        super(id, description);
        this.sendStatus = sendStatus;
    }

    public boolean isFinish(){
        return  InstructionStatusEnum.HANDLE_SUCCESS.getStatus().equals(sendStatus)
                || InstructionStatusEnum.AFTERJUDGE_ERROR.getStatus().equals(sendStatus);

    }

}