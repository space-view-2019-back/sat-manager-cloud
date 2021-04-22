package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RSatelliteInstruction implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 指令规则类型

１.前判
２.后判
     */
    private Integer instructionType;

    /**
     * b_instruction_rule　规则id
     */
    private String instructionRuleId;


}
