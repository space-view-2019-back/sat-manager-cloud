package com.ht.info.entity;

import java.io.Serializable;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BSatellite implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-serial4
     */
    private Integer id;

    /**
     * 卫星名称（中文）
     */
    private String cnName;

    /**
     * 卫星名称（英文）
     */
    private String enName;

    /**
     * 固定遥测区包识别码（十六进制）
     */
    private String fixedPkgCode;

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
}
