package com.ht.cloud.bo.instruction;

import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 程控数据块中指令内容
 * @author: JiachengLai
 * @create: 2021-07-06
 **/

@Data
public class InstructionBlockContent {
    /**
     * 时间偏移量
     */
    private Integer offsetTime;

    /**
     * 间接指令id
     */
    private Long instructionId;

    /**
     * 间接指令内容
     */
    private String instructionContent;
}
