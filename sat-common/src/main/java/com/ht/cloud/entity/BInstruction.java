package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.enums.InstructionTypeEnum;
import lombok.*;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BInstruction implements Serializable {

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
     * 指令类型 1-直接指令 2-间接指令 3-程控指令块 4-程控数据块 ,参考：InstructionTypeEnum
     */
    private InstructionTypeEnum type;

    /**
     * 指令内容
     */
    private String content;

    /**
     * 指令包装内容
     */
    @TableField(exist = false)
    private String contentBlock;

    /**
     * 是否可以发送该指令  t-不可以  f - 可以
     */
    private Boolean isDisable;

    /**
     * satellite表id
     */
    private Long satelliteId;

    /**
     * 指令类型
     */
    private String category;


}
