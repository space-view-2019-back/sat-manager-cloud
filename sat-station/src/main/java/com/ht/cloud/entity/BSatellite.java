package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BSatellite implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)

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
    private Long dataTransmitBootTimeLimit;

    /**
     * 载荷与数传间隔时间,单位:秒
     */
    private Long payloadTransmitIntervalLimit;

    /**
     * 是否可以发送指令( t-是 f-否 )
     */
    private Boolean sendInstruction;

    /**
     * 卫星别名（主要用于前端展示使用）
     */
    private String alias;

    /**
     * 卫星所属星座ID
     */
    private Long constellationId;

    /**
     * 地面站 卫星目录号
     */
    private String stationCatalogNumber;


}
