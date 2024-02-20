package com.ht.cloud.model.bo.geo;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-09-14
 **/
@Data
public class GeoJsonFeature {
    private String type = "Feature";

    private Map<String, Object> properties = new HashMap<>();

    private GeoJsonGeometry geometry;
}
