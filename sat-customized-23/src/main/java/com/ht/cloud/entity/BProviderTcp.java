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
 * @since 2021-07-15
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BProviderTcp implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long providerId;

    private String name;

    private String host;

    private Long port;

    private Boolean isDisable;

    /**
     * 卫星iD
     */
    private Long satelliteId;

    private Boolean isTest;

    /**
     * 使用类型：1 接收遥测帧  2 发送指令
     */
    private Integer type;

    private String tcpDesc;

    /**
     * t  服务端 ||
     * f  客户端
     */
    private Boolean isServer;


}
