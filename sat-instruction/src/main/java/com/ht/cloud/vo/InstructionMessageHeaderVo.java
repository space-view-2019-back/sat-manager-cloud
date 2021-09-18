package com.ht.cloud.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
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


    /**
     * 1 自动发送指令 2 听口令指令';
     */
    private Integer instructionSendType;
    
   
    private boolean isProcessing = false;

    /**
     * 指令前后判日志
     */
    private Map<String, List<InstructionMessageDetailVo>> judgeLog;

    /**
     * 遥测参数列表
     */
    private List<InstructionParamVo> paramData;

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

    public void clearMsg() {
//        this.judgeLog = null;
        this.paramData = new ArrayList<>();
    }

    public InstructionMessageHeaderVo(Long id, String description, Integer sendStatus) {
        super(id, description);
        this.sendStatus = sendStatus;
    }

}