package com.ht.cloud.vo;

import com.ht.cloud.enums.QueueStatusEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionSendConfigDetailVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 重发次数
     */
    private Integer reSendCount;


    /**
     * 重发间隔
     */
    private Integer reSendInterval;


    /**
     * 队列操作，参考QueueStatusEnum
     */
    private QueueStatusEnum operation;

    /**
     * 发送次数
     */
    private Integer sendCount = 0;

}