package com.ht.info.vo.instruction.susat1;

import lombok.Data;

/**
 * @program: sat_manager
 * @description: 苏丹一号间接指令
 * @author: JiachengLai
 * @create: 2020-12-07
 **/

@Data
public class IndirectInstruction {
    private String name;// 间接指令名称
    private String code;// 间接指令代码
    private String description;// 间接指令备注
    private Long execTime;// 间接指令星时

    public IndirectInstruction(String code, Long execTime, String description) {
        this.code = code;
        this.execTime = execTime;
        this.description = description;
    }
}
