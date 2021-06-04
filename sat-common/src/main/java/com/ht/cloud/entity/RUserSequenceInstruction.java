package com.ht.cloud.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-04
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserSequenceInstruction implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键id-雪花算法
     */
    private Long id;

    /**
     * instruction表id
     */
    private Long instructionId;

    /**
     * user_sequence表id
     */
    private Long sequenceId;

    /**
     * 指令发送类型
     */
    private Integer instructionSendType;


}
