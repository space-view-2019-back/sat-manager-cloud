package com.ht.cloud.vo;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionMessageDetailVo extends InstructionMessageVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 指令状态更新时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /**
     * 0  中止状态，不能发送指令和操作【开始】和【暂停】按钮
     *	1  暂停状态，可以发送指令和操作【暂停】按钮 ，显示【开始】按钮
     *	2  正常状态，不可以发送指令和操作【开始】按钮，显示【暂停】按钮
     */
    private Integer queueStatus = 2; 
    
    
    /**
     * 队列描述
     */
    private String queueStatusDesc; 
    
    /**
     * 1 自动发送指令 2 听口令指令';
     */
    private Integer instructionSendType;
    
    /**
     * 指令前后判日志
     */
    private Map<String, List<InstructionMessageVo>> judgeLog;
    
    /**
     * 遥测参数列表
     */
    private List<InstructionParamVo> paramData;
    
    public void clearMsg() {
        this.judgeLog = null;
        this.paramData = null;
    }

    public InstructionMessageDetailVo(Long id, String description, Integer sendStatus) {
       super(id, description, sendStatus);
    }
    
}