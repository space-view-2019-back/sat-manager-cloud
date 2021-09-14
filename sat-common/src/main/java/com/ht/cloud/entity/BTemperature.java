package com.ht.cloud.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-09-10
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BTemperature implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 参数代号
     */
    private String paramCode;

    /**
     * 电阻R的计算公式
     */
    private String rFormula;

    /**
     * 固定值a
     */
    private Double valueA;

    /**
     * 固定值b
     */
    private Double valueB;

    /**
     * 固定值c
     */
    private Double valueC;

    /**
     * 卫星id
     */
    private Long satelliteId;


}
