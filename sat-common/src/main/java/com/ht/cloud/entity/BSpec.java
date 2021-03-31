package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-26
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-UUID
     */
    private String id;

    /**
     * 温度代号
     */
    private String code;

    /**
     * 温度描述
     */
    private String specDesc;

    /**
     * 参考电压
     */
    private Double refV;

    /**
     * 系数C
     */
    private Double refC;

    /**
     * 上拉电阻
     */
    private Double refR;

    /**
     * 热敏电阻拟合参数a
     */
    private Double valueA;

    /**
     * 热敏电阻拟合参数b
     */
    private Double valueB;

    /**
     * 热敏电阻拟合参数c
     */
    private Double valueC;

    /**
     * b_satellite表id
     */
    private Long satelliteId;


}
