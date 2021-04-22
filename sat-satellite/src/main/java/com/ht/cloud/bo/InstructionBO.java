package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

@Data
public class InstructionBO {

    private static final long serialVersionUID = 1L;

    /**
     * id 雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 参数code
     */
    private String code;

    /**
     * 参数name
     */
    private String name;

    /**
     * 指令类型  0-直接指令  1-间接指令

     */
    private Integer type;

    /**
     * 指令长度
     */
    private Integer length;

    /**
     * 指令内容
     */
    private String content;

    /**
     * 是否可以发送该指令  t-不可以  f - 可以
     */
    private Boolean isDisable;

    /**
     * satellite表id

     */
    private Long satelliteId;

}
