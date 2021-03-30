package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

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
 * @since 2020-11-26
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BTle implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * TLE名称
     */
    private String name;

    /**
     * 两行数第一行
     */
    private String tleLine1;

    /**
     * 两行数第二行
     */
    private String tleLine2;

    /**
     * 两行数获取时间
     */
    private LocalDateTime insertTime;

    /**
     * 两行数星历时间
     */
    private LocalDateTime tleTime;

    /**
     * b_satellite表id
     */
    private Long satelliteId;
}
