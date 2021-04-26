package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author LJH
 * @since 2021-04-26
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BStation implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    private Long id;

    /**
     * 地面站名称
     */
    private String name;

    /**
     * 地面站运营商名称
     */
    private String provider;

    /**
     * cesium上标注地面站label颜色，值为颜色英文，例如white/yellow
     */
    private String labelColor;

    /**
     * cesium上标注地面站label偏移量，值为Json，例如{"x":0,"y":20}
     */
    private String labelOffset;

    /**
     * cesium上标注的地面站point颜色，值为颜色hex，例如#2C547E
     */
    private String pointColor;

    /**
     * 地面站经度
     */
    private Double longitude;

    /**
     * 地面站纬度
     */
    private Double latitude;

    /**
     * 地面站高程
     */
    private Double altitude;

    /**
     * 天线口径（m）
     */
    private Double antennaAperture;

    /**
     * 负责人
     */
    private String manager;

    /**
     * 负责人联系方式
     */
    private String managerMobile;

    /**
     * 站点是否启用(t-启用 f-禁用)
     */
    private Boolean status;

    /**
     * 地面站描述
     */
    private String description;


}
