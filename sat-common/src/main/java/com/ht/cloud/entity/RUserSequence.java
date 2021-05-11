package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-05-11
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
    private String name;

    /**
     * 指令ID集合
     */
    private String content;

    /**
     * 序列描述
     */
    private String desc;

    /**
     * satellite表主键
     */
    private Long satelliteId;

    /**
     * user表主键
     */
    private Long userId;


}
