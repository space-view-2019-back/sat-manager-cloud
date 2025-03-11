package com.ht.cloud.model.bo.geo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.utils.OpenWeatherUtil;
import com.ht.cloud.utils.geojson.GeoToolsUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Geometry;

import java.time.LocalDateTime;

/**
 * 成像可见性结果类，包含成像时间、区域、可见性及相关数据
 * 该类用于存储卫星成像的相关信息，主要包括成像时间、起止区域、可见区域及其他辅助数据。
 * @program: sat-manager-cloud
 * @description: 用于描述卫星成像任务的时间、区域、可见性及其他相关数据
 * @author: JiachengLai
 * @create: 2021-09-15
 */
@Slf4j
@Data
public class ImagingVisibilityResult {

    /**
     * 预计开始时间（UTC+8）
     */
    private LocalDateTime startTime;

    /**
     * 预计结束时间（UTC+8）
     */
    private LocalDateTime endTime;

    /**
     * 预计时长（秒）
     */
    private Long duration;

    /**
     * 成像开始区域的几何特征
     */
    @JsonIgnore
    private Geometry startAreaGeometry;

    /**
     * 成像开始区域的GeoJson字符串表示
     */
    private String startAreaGeoJson;

    /**
     * 成像结束区域的几何特征
     */
    @JsonIgnore
    private Geometry endAreaGeometry;

    /**
     * 成像结束区域的GeoJson字符串表示
     */
    private String endAreaGeoJson;

    /**
     * 可见区域的几何特征
     */
    @JsonIgnore
    private Geometry visibleAreaGeometry;

    /**
     * 可见区域的GeoJson字符串表示
     */
    private String visibleAreaGeoJson;

    /**
     * 升轨标志，表示轨道是否上升
     */
    private Boolean ascendingFlag;

    /**
     * 云量数据
     * 包含关于卫星可视区域内云层的相关信息
     */
    private OpenWeatherUtil.CloudData cloudData;

    /**
     * 太阳信息
     * 包含太阳高度角、方位角等相关数据
     */
    private PointSolarInfo pointSolarInfo;

    /**
     * 设置成像开始区域的几何特征，同时更新GeoJson表示
     * @param startAreaGeometry 成像开始区域的几何对象
     */
    public void setStartAreaGeometry(Geometry startAreaGeometry) {
        this.startAreaGeometry = startAreaGeometry;
        this.startAreaGeoJson = GeoToolsUtil.toFeatureGeoJson(startAreaGeometry);
    }

    /**
     * 设置成像结束区域的几何特征，同时更新GeoJson表示
     * @param endAreaGeometry 成像结束区域的几何对象
     */
    public void setEndAreaGeometry(Geometry endAreaGeometry) {
        this.endAreaGeometry = endAreaGeometry;
        this.endAreaGeoJson = GeoToolsUtil.toFeatureGeoJson(endAreaGeometry);
    }

    /**
     * 设置可见区域的几何特征，同时更新GeoJson表示
     * @param visibleAreaGeometry 可见区域的几何对象
     */
    public void setVisibleAreaGeometry(Geometry visibleAreaGeometry) {
        this.visibleAreaGeometry = visibleAreaGeometry;
        this.visibleAreaGeoJson = GeoToolsUtil.toFeatureGeoJson(visibleAreaGeometry);
    }
}
