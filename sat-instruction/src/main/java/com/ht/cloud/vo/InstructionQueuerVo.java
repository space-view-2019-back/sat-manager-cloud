package com.ht.cloud.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionQueuerVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 0  中止状态，不能发送指令和操作【开始】和【暂停】按钮
     * 1  暂停状态，可以发送指令和操作【暂停】按钮 ，显示【开始】按钮
     * 2  正常状态，不可以发送指令和操作【开始】按钮，显示【暂停】按钮
     */
    private Integer queueStatus = 2;

    /**
     * 队列描述
     */
    private String queueStatusDesc;

    /**
     * 指令详情列表
     */
    private List<InstructionMessageHeaderVo> messageList = new LinkedList<>();
    
    /**
     * 遥测参数列表
     */
    private CopyOnWriteArrayList<InstructionParamVo> paramData = new CopyOnWriteArrayList<>();

}