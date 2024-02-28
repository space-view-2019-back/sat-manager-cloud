package com.ht.cloud.utils.geojson;

import org.geotools.api.feature.simple.SimpleFeature;
import org.geotools.api.feature.simple.SimpleFeatureType;
import org.geotools.api.referencing.FactoryException;
import org.geotools.api.referencing.crs.CoordinateReferenceSystem;
import org.geotools.feature.DefaultFeatureCollection;
import org.geotools.feature.FeatureCollection;
import org.geotools.feature.simple.SimpleFeatureBuilder;
import org.geotools.feature.simple.SimpleFeatureTypeBuilder;
import org.geotools.geojson.feature.FeatureJSON;
import org.geotools.referencing.CRS;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-02-20
 **/
public class GeoJsonUtil {
    /**
     * 从GeoJSON字符串读取并解析FeatureCollection。
     * 该方法使用GeoTools库中的FeatureJSON类来解析GeoJSON格式的字符串，
     * 并将其转换为FeatureCollection对象，该对象包含了一系列的SimpleFeature。
     *
     * @param geoJsonString GeoJSON格式的字符串
     * @return 解析得到的FeatureCollection对象，包含了GeoJSON字符串中定义的所有地理特征
     * @throws IOException 如果读取或解析GeoJSON字符串时发生错误
     */
    public static FeatureCollection<?, SimpleFeature> readFeatureCollection(String geoJsonString) throws IOException {
        return new FeatureJSON().readFeatureCollection(new StringReader(geoJsonString));
    }

    public static String toGeoJson(SimpleFeature simpleFeature) {
        StringWriter writer = new StringWriter();
        FeatureJSON fjson = new FeatureJSON();
        try {
            fjson.writeFeature(simpleFeature, writer);
            return writer.toString();
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 使用 GeoTools 将给定的 Geometry 对象转换为可以被 Leaflet 加载的 FeatureCollection GeoJSON 字符串。
     *
     * @param geometry 要转换的 Geometry 对象
     * @return 转换后的 FeatureCollection GeoJSON 字符串，如果转换过程中出现错误，则返回 null
     */
    public static String toFeatureCollectionGeoJson(Geometry geometry) {
        try {
            // 创建一个简单特征类型构建器，并设置名称和几何属性类型
            SimpleFeatureTypeBuilder typeBuilder = new SimpleFeatureTypeBuilder();
            typeBuilder.setName("Location");
            if (geometry.getSRID() != 0) {
                try {
                    // 从 SRID 创建 CoordinateReferenceSystem
                    CoordinateReferenceSystem crs = CRS.decode("EPSG:" + geometry.getSRID());
                    typeBuilder.setCRS(crs); // 设置坐标参考系统
                } catch (FactoryException e) {
                    e.printStackTrace(); // 处理可能的 CRS 解码错误
                    return null;
                }
            }
            typeBuilder.add("location", geometry.getClass());

            // 创建简单特征类型
            SimpleFeatureType type = typeBuilder.buildFeatureType();

            // 使用 SimpleFeatureBuilder 根据简单特征类型和几何对象创建特征
            SimpleFeatureBuilder featureBuilder = new SimpleFeatureBuilder(type);
            featureBuilder.add(geometry);
            SimpleFeature feature = featureBuilder.buildFeature(null);

            // 创建 FeatureCollection 并添加刚创建的 Feature
            DefaultFeatureCollection featureCollection = new DefaultFeatureCollection("internal", type);
            featureCollection.add(feature);

            // 使用 FeatureJSON 将 FeatureCollection 转换为 GeoJSON
            FeatureJSON fjson = new FeatureJSON();
            StringWriter writer = new StringWriter();
            fjson.writeFeatureCollection(featureCollection, writer);

            return writer.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 根据给定的多边形几何对象创建一个SimpleFeature对象。
     * 这个函数首先定义了一个包含几何属性的SimpleFeatureType，然后使用SimpleFeatureBuilder根据这个类型
     * 和给定的多边形几何对象来构建一个SimpleFeature。
     *
     * @param polygon 多边形几何对象，用于构建SimpleFeature
     * @return 构建好的SimpleFeature对象
     */
    public static SimpleFeature createSimpleFeature(Polygon polygon) {
        // 定义FeatureType
        SimpleFeatureTypeBuilder typeBuilder = new SimpleFeatureTypeBuilder();
        typeBuilder.setName("FeatureType");
        typeBuilder.add("geometry", Polygon.class);  // 添加几何属性
        SimpleFeatureType type = typeBuilder.buildFeatureType();

        // 使用SimpleFeatureBuilder创建SimpleFeature
        SimpleFeatureBuilder featureBuilder = new SimpleFeatureBuilder(type);
        featureBuilder.add(polygon);  // 设置几何属性为我们的多边形
        return featureBuilder.buildFeature(null);  // ID设置为null，表示自动生成
    }
}
