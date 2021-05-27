package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author LJH
 * @since 2021-05-13
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserSequence implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 序列id-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 序列名
     */
    private String label;

    /**
     * 指令ID集合
     */
    private String content;

    /**
     * satellite表主键
     */
    private Long satelliteId;

    /**
     * user表主键
     */
    private Long userId;

    /**
     * 队列描述
     */
    private String description;
    /**
     * 排序
     */
    private Integer sort;
    /*==========================自定义参数===========================*/
    /**
     * 快速队列包含的指令集合
     */
    @TableField(exist = false)
    private List<BInstruction> instructionList;


}
