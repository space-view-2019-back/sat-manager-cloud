package com.ht.cloud.bo;

import lombok.Data;
import org.orekit.bodies.GeodeticPoint;

/**
 * @program: sat-manager-cloud
 * @description: 待分析目标地点
 * @author: JiachengLai
 * @create: 2022-04-22
 **/

@Data
public class Point {

    /**
     * latitude/longitude unit type
     */
    private boolean isRad;

    /**
     * latitude of the point (rad)
     */
    private double latitude;

    /**
     * longitude of the point (rad)
     */
    private double longitude;

    /**
     * altitude of the point (m)
     */
    private double altitude;

    public Point(boolean isRad, double longitude, double latitude, double altitude) {
        this.isRad = isRad;
        this.altitude = altitude;
        if (isRad) {
            /* when the unit is rad */
            this.latitude = latitude;
            this.longitude = longitude;
        } else {
            /* when the unit is deg */
            this.latitude = Math.toRadians(latitude);
            this.longitude = Math.toRadians(longitude);
        }
    }

    public GeodeticPoint getGeodeticPoint() {
        return new GeodeticPoint(this.latitude, this.longitude, this.altitude);
    }
}
