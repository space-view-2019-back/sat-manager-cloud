package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserInstructionSequence implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键id-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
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
     * 创建快速队列用户id
     */
    private Long userId;

    /**
     * 卫星id
     */
    private Integer satelliteId;


}
