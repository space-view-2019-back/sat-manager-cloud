package com.ht.cloud.vo;

import com.ht.cloud.enums.InstructionHandleResultEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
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
     * 发送描述
     */
    protected String description;


    protected InstructionHandleResultEnum judgeStatus;

    public InstructionMessageDetailVo(Long id, String description, InstructionHandleResultEnum judgeStatus) {
        this(id, description);
        this.judgeStatus = judgeStatus;
    }

    public InstructionMessageDetailVo(Long id, String description) {
        super();
        this.id = id;
        this.description = description;
    }

}