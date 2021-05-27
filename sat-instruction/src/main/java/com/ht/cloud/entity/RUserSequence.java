package com.ht.cloud.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserSequence implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 序列id-雪花算法
     */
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
     * 快速队列描述
     */
    private String description;


}
