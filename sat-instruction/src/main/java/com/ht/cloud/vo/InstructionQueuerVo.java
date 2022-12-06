package com.ht.cloud.vo;

import com.ht.cloud.utils.JacksonUtil;
import lombok.*;

import java.io.Serializable;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Data
@NoArgsConstructor
@Builder
@AllArgsConstructor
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
     * 队列名称
     */
    private String queueName;

    /**
     * 是否正在处理
     */
    private boolean isProcessing;

    /**
     * 队列描述
     */
    private String queueStatusDesc;

    /**
     * 指令分组详情列表
     */
    private List<InstructionMessageHeaderGroupVo> groupMessageList = new LinkedList<>();

}