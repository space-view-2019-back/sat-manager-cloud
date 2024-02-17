package com.ht.cloud.model.bo.geo;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.utils.OpenWeatherUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-09-15
 **/

@Slf4j
@Data
public class AreaVisibleDetail {
    /**
     * 预计开始时间
     */
    private LocalDateTime startTime;

    /**
     * 预计结束时间
     */
    private LocalDateTime endTime;

    /**
     * 预计时长
     */
    private Long duration;

    /**
     * 开始可见时区域（经度在前，纬度在后的二维数组）
     */
    private double[][] startArea;

    /**
     * 开始可见时区域GeoJson
     */
    private GeoJson startAreaGeoJson;

    /**
     * 结束可见时区域（经度在前，纬度在后的二维数组）
     */
    private double[][] endArea;

    /**
     * 结束可见时区域GeoJson
     */
    private GeoJson endAreaGeoJson;

    /**
     * 可见区域（纬度最大、纬度最小的点相连）
     */
    private double[][] visibleArea;

    /**
     * 可见时区域GeoJson
     */
    private GeoJson visibleAreaGeoJson;

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 升轨还是降轨
     */
    private Boolean isRising;

    /**
     * 云量数据
     */
    private OpenWeatherUtil.CloudData cloudData;

    /**
     * 太阳信息
     */
    private PointSolarInfo pointSolarInfo;

    /**
     * 计算可见区域
     */
    public void calcVisibleArea() {
        if (ObjectUtil.isNull(startArea) || ObjectUtil.isNull(endArea)) {
            throw new RuntimeException("计算可见区域失败，startArea或endArea为空！");
        }

        /* 判断是升轨还是降轨 */
        this.isRising = endArea[0][1] > startArea[0][1];

        /* 组成可见范围区域 */
        this.visibleArea = new double[][]{
                {startArea[0][0], startArea[0][1]},
                {startArea[1][0], startArea[1][1]},
                {endArea[2][0], endArea[2][1]},
                {endArea[3][0], endArea[3][1]},
        };

        GeoJson geoJson = GeoJson.constructGeoJson(1, this.visibleArea);
        this.visibleAreaGeoJson = geoJson;
        // log.info("对目标点分析完毕，当前区域可见范围GeoJson为{}", geoJson.getFeaturesJson());
        // log.info("=========================================================================");
    }

    public void setStartArea(double[][] startArea) {
        this.startArea = startArea;
        this.startAreaGeoJson = GeoJson.constructGeoJson(1, startArea);
    }

    public void setEndArea(double[][] endArea) {
        this.endArea = endArea;
        this.endAreaGeoJson = GeoJson.constructGeoJson(1, endArea);
    }
}
