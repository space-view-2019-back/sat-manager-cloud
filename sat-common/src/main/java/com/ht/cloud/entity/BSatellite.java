package com.ht.cloud.entity;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import java.io.Serializable;
import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-03-30
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BSatellite implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    private Long id;

    /**
     * 卫星名称（中文）
     */
    private String cnName;

    /**
     * 卫星名称（英文）
     */
    private String enName;

    /**
     * 美国航天部队分配给卫星的目录号
     */
    private String catalogNumber;

    /**
     * 在Cesium上显示的名称
     */
    private String labelName;

    /**
     * 是否启用(t-启动 f-禁用)
     */
    private Boolean status;

    /**
     * 发射时间
     */
    private LocalDateTime launchTime;

    /**
     * 卫星寿命
     */
    private LocalDateTime lifeTime;

    /**
     * 载荷开机时间,单位:秒

     */
    private Long payloadBootTimeLimit;

    /**
     * 数传开机时间,单位:秒
     */
    private Long dataTransmitBootTimeLimit ;

    /**
     * 载荷与数传间隔时间,单位:秒
     */
    private Long payloadTransmitIntervalLimit;
    /*=============================以下为自定义参数===========================*/

    /**
     * 卫星详情信息
     */
    @TableField(exist = false)
    private List<BSatellite> bSatelliteDetails;
}
