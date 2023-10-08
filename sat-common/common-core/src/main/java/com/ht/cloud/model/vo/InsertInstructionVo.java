package com.ht.cloud.model.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

@Data
@EqualsAndHashCode(callSuper = false)
public class InsertInstructionVo implements Serializable {

    private static final long serialVersionUID = 1L;


    /**
     * 指令ID
     */
    private Long id;

    private Integer sendType;

    private InsertInsCustomBlockVo dataBlock;
}