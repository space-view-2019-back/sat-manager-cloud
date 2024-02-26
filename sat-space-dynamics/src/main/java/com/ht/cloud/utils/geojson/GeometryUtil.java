package com.ht.cloud.utils.geojson;

import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-02-25
 **/
public class GeometryUtil {

    /**
     * 将多个时刻的FOV几何对象合并为一个总的几何对象。
     *
     * @param fovGeometries 表示各个时刻FOV的几何对象列表
     * @return 合并后的总几何对象，表示整个时间段内的FOV覆盖区域
     */
    public static Geometry union(List<Geometry> fovGeometries) {
        GeometryFactory geometryFactory = new GeometryFactory();
        // 初始化一个空的几何对象作为合并的基础
        Geometry combinedGeometry = geometryFactory.createGeometryCollection(null);

        // 遍历列表中的每个几何对象，并将它们与当前的合并结果进行并集操作
        for (Geometry geometry : fovGeometries) {
            // 如果当前几何对象不为空，则与之前的合并结果进行并集操作
            if (geometry != null) {
                combinedGeometry = combinedGeometry.union(geometry);
            }
        }

        return combinedGeometry;
    }
}
