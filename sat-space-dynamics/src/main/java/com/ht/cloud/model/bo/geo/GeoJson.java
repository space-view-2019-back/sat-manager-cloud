package com.ht.cloud.model.bo.geo;

import com.ht.cloud.utils.ArrayUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: GeoJson对象
 * @author: JiachengLai
 * @create: 2021-09-14
 **/
@Data
public class GeoJson {

    private String type = "FeatureCollection";

    private List<GeoJsonFeature> features = new ArrayList<>();

    /**
     * @param type  1-数组内数据，经度在前纬度在后 2-数组内数据，纬度在前经度在后
     * @param areas 目标区域List
     */
    public static GeoJson constructGeoJson(Integer type, List<double[][]> areas) {
        GeoJson geoJson = new GeoJson();
        areas.forEach(area -> {
            GeoJsonFeature geoJsonFeature = new GeoJsonFeature();
            GeoJsonGeometry geoJsonGeometry = new GeoJsonGeometry();
            double[][][] coordinates = new double[1][][];

            /* 判断传入的区域目标是否首尾相连 */
            int areaPointsNum = area.length;
            if (area[0][0] != area[areaPointsNum - 1][0] || area[0][1] != area[areaPointsNum - 1][1]) {
                double[][] newArea = new double[areaPointsNum + 1][2];
                ArrayUtil.copy(area, newArea);
                newArea[areaPointsNum] = area[0];
                area = newArea;
            }

            /* 处理后的目标区域判断经纬度顺序，不正确则矫正 */
            if (type == 1) {
                coordinates[0] = area;
            } else {
                final int length = area.length;
                double[][] coordinate = new double[length][2];
                for (int i = 0; i < length; i++) {
                    coordinate[i] = new double[]{area[i][1], area[i][0]};
                }
                coordinates[0] = coordinate;
            }
            geoJsonGeometry.setCoordinates(coordinates);
            geoJsonFeature.setGeometry(geoJsonGeometry);
            geoJson.getFeatures().add(geoJsonFeature);
        });
        return geoJson;
    }

    /**
     * @param type  1-数组内数据，经度在前纬度在后 2-数组内数据，纬度在前经度在后
     * @param areas 单个目标区域
     */
    public static GeoJson constructGeoJson(Integer type, double[][] areas) {
        List<double[][]> list = new ArrayList<>();
        list.add(areas);
        return constructGeoJson(type, list);
    }

    /**
     * 获取Features的Json
     */
    public String getFeaturesJson() {
        return JacksonUtil.toJsonString(this.getFeatures());
    }

    /**
     * 获取完全的GeoJson
     */
    public String getGeoJson() {
        return String.format("{ \"type\": \"FeatureCollection\", \"features\":%s}", this.getFeaturesJson());
    }
}
