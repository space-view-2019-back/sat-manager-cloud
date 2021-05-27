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
     * 0-等待处理 
	12-前判中 13-前判通过
	21-等待发送 22-发送中 23-发送成功 24-发送失败
	31-等待后判 32-后判中 33-后判成功 34-后判失败
	41-上注成功 51 中止
	 */
    protected Integer sendStatus;
    
    /**
     * 1. 自动判断  2. 人工判断
     */
    private Integer judgeType;
    
    public InstructionMessageVo(Long id, String description, Integer sendStatus) {
        super();
        this.id = id;
        this.description = description;
        this.sendStatus = sendStatus;
    }
    
}