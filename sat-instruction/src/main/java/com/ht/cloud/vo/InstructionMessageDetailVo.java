package com.ht.cloud.vo;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
//        this.judgeLog = null;
        this.paramData = new ArrayList<>();
    }

    public InstructionMessageDetailVo(Long id, String description, Integer sendStatus) {
       super(id, description, sendStatus);
    }
    
}