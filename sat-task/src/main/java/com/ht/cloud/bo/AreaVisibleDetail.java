package com.ht.cloud.bo;

import cn.hutool.core.util.ObjectUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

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
     * 计算可见区域
     */
    public void calcVisibleArea() {
        if (ObjectUtil.isNull(startArea) || ObjectUtil.isNull(endArea)) {
            throw new RuntimeException("计算可见区域失败，startArea或endArea为空！");
        }
        List<String> areas = new ArrayList<>();
        for (double[] area : startArea) {
            areas.add(area[0] + "_" + area[1]);
        }
        for (double[] area : endArea) {
            areas.add(area[0] + "_" + area[1]);
        }
        /* 根据纬度进行排序 */
        areas = areas.stream().sorted(Comparator.comparingDouble(e -> Double.parseDouble(e.split("_")[1])))
                .collect(Collectors.toList());

        /* 组成可见范围区域 */
        int size = areas.size();
        String[] firstPoints = areas.get(1).split("_");
        String[] secondPoints = areas.get(0).split("_");
        String[] thirdPoints = areas.get(size - 2).split("_");
        String[] fourthPoints = areas.get(size - 1).split("_");
        this.visibleArea = new double[][]{
                {Double.parseDouble(firstPoints[0]), Double.parseDouble(firstPoints[1])},
                {Double.parseDouble(secondPoints[0]), Double.parseDouble(secondPoints[1])},
                {Double.parseDouble(thirdPoints[0]), Double.parseDouble(thirdPoints[1])},
                {Double.parseDouble(fourthPoints[0]), Double.parseDouble(fourthPoints[1])},
        };
        GeoJson geoJson = GeoJson.constructGeoJson(1, this.visibleArea);
        this.visibleAreaGeoJson = geoJson;
        log.info("对目标点分析完毕，当前区域可见范围GeoJson为{}", geoJson.getFeaturesJson());
        log.info("=========================================================================");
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
