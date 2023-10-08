package com.ht.cloud.model.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionMessageDetailVo implements Serializable {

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
     * 判据状态，详情查看 InsJudgeStatusEnum
     */
    protected Integer judgeStatus;

    public InstructionMessageDetailVo(Long id, String description, Integer judgeStatus) {
        this(id, description);
        this.judgeStatus = judgeStatus;
    }

    public InstructionMessageDetailVo(Long id, String description) {
        super();
        this.id = id;
        this.description = description;
    }

}