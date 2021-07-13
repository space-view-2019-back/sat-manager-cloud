package com.ht.cloud.vo;

import java.io.Serializable;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionMessageVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    protected Long id;

    /**
     * 指令描述
     */
    protected String description;

    /**
     * 1. 自动判断  2. 人工判断
     */
    private Integer judgeType;
    
    /**
     * 判据状态，详情查看 InsJudgeStatusEnum
     */
    protected Integer judgeStatus;
    
    public InstructionMessageVo(Long id, String description,Integer judgeStatus) {
        this(id,description);
        this.judgeStatus = judgeStatus;
    }
    
    public InstructionMessageVo(Long id, String description) {
        super();
        this.id = id;
        this.description = description;
    }
    
}