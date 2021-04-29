package com.ht.cloud.vo;

import java.io.Serializable;
import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class InstructionVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    private Long id;

    /**
     * 排序
     */
    private Long sort;
    
    /**
     * 卫星ID
     */
    private Long satelliteId;
    
    /**
     * 待插入当前指令ID
     */
    private Long insId;
    
    /**
     * 指令队列
     */
    private List<InstructionVo> insList;

}