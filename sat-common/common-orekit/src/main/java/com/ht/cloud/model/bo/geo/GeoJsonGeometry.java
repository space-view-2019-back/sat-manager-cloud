package com.ht.cloud.model.bo.geo;

import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-09-14
 **/
@Data
public class GeoJsonGeometry {
    private String type = "Polygon";

    /**
     * 目标点坐标
     * [[
     * [lon1,lat1],
     * [lon2,lat2],
     * ...
     * ]]
     */
    private double[][][] coordinates;
}