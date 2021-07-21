package com.ht.cloud.bo;

import lombok.Data;

import java.util.List;

@Data
public class StationBO {
    //寰宇地面站接口参数接收
    /**
     * 地面站ID
     */
    private String stationId;
    /**
     * 地面站名称
     */
    private String stationName;
    /**
     * 供应商
     */
    private String provider;
    /**
     * 经度
     */
    private Double longitude;
    /**
     * 纬度
     */
    private Double latitude;
    /**
     * 高度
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
     * 地面站健康状况
     */
    private Boolean status;
    /**
     * 地面站健康状态描述（地面站不可用原因等）
     */
    private String description;
    /**
     * 是否卫星正在过境
     */
    private Boolean isPassing;
    /**
     * 当前地面站仰角
     */
    private Double currentElevation;
    /**
     * 地面站频段详情
     */
    private List<StationDetailBO> details;
}
