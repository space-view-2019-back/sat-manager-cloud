package com.ht.cloud.model.vo;

import com.ht.cloud.model.enums.InsSendTypeEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InsertInstructionVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 指令ID
     */
    private Long id;

    private Integer sendType;

    private InsertInsCustomBlockVo dataBlock;

    public InsertInstructionVo(InsertInsCustomBlockVo dataBlock) {
        this.dataBlock = dataBlock;
        this.sendType = InsSendTypeEnum.AUTO.getType();
    }
}