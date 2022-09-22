package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-21
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BProviderTcp implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 运营商id，对应b_provider表id
     */
    private Long providerId;

    /**
     * tcp名称
     */
    private String name;

    /**
     * tcp域名
     */
    private String host;

    /**
     * tcp端口
     */
    private Integer port;

    /**
     * 是否禁用，true-禁用 false-启用
     */
    private Boolean isDisable;

    /**
     * 卫星id，对应b_satellite表id
     */
    private Long satelliteId;

    /**
     * 是否为测试tcp，true-测试 false-正式
     */
    private Boolean isTest;

    /**
     * 使用类型，1-遥测帧接收  2-指令发送 3-实时数传接收
     */
    private Integer type;

    /**
     * tcp描述
     */
    private String tcpDesc;
    
    
    /**
     * 两行编号，空则使用卫星的两行编号
     */
    private String catalogNumber;

    /**
     * tcp类型，true-服务端 false-客户端
     */
    private Boolean isServer;

    /**
     * 自定义帧长度（需减去1ACFFC1D ），仅在直连下生效
     */
    private Integer frameLength;

    @TableField(exist = false)
    private BProvider provider;

    @TableField(exist = false)
    private BSatellite satellite;
    
    @TableField(exist = false)
    private String typeDesc;
    
    @TableField(exist = false)
    @JsonProperty("isConnect")
    private boolean isConnect;
    
    /**
     * 返回供应商是用的卫星两行
     * @param satCatalogNumber  卫星资源配置的卫星两行
     * @return
     */
    public String getCatalogNumber(String satCatalogNumber) {
       return StringUtils.isEmpty(this.catalogNumber)?satCatalogNumber:this.catalogNumber;
    }
}
