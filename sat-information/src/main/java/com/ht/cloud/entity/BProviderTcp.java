package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.TableField;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BProviderTcp implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long providerId;

    private String name;

    private String host;

    private Integer port;

    private Boolean isDisable;

    /**
     * 卫星iD，每个卫星对应的TCP端口，如果为空，运营商只会使用一个端口
     */
    private Long satelliteId;

    private Boolean isTest;

    private Boolean isServer;

    /**
     * 使用类型：1 接收遥测帧 2 发送指令
     */
    private Integer type;

    private String tcpDesc;

    @TableField(exist = false)
    private BProvider provider;

    @TableField(exist = false)
    private BSatellite satellite;

}
