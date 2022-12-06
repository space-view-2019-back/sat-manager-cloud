package com.ht.cloud.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionSendConfigVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 前判配置
     */
    private InstructionSendConfigDetailVo beforeJudge;

    /**
     * 发送地面站配置
     */
    private InstructionSendConfigDetailVo sendStation;

    /**
     * 后判配置
     */
    private InstructionSendConfigDetailVo afterJudge;


    /**
     * 指令发送间隔(QueueTypeEnum)
     */
    private Map<Integer,Integer> insSendInterval;

}