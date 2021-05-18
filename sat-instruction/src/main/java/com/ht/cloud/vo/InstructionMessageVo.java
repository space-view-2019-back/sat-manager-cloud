package com.ht.cloud.vo;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class InstructionMessageVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    private Long id;

    /**
     * 指令描述
     */
    private String description;

    /**
     * 0-等待处理 
	12-前判中 13-前判通过
	21-等待发送 22-发送中 23-发送成功 24-发送失败
	31-等待后判 32-后判中 33-后判成功 34-后判失败
	41-上注成功 51 中止
	 */
    private Integer sendStatus;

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
     * 指令前后判日志
     */
    private Map<String, List<InstructionMessageVo>> judgeLog;
    
    /**
     * 遥测参数列表
     */
    private List<InstructionMessageVo> paramData;

}