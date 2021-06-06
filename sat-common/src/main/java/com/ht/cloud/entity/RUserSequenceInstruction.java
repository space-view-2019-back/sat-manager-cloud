package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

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
     * 指令发送类型
     */
    private Integer instructionSendType;
    /**
     * 快速队列包含的指令集合
     */
    @TableField(exist = false)
    private List<BInstruction> instructionList;
}
