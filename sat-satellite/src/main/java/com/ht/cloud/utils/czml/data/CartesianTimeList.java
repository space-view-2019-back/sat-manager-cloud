package com.ht.cloud.utils.czml.data;

import cesiumlanguagewriter.Cartesian;
import cesiumlanguagewriter.JulianDate;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class CartesianTimeList {
    private List<Cartesian> positions;
    private List<JulianDate> times;

    public CartesianTimeList() {
    }

    public List<Cartesian> getPositions() {
        return this.positions;
    }

    public void setPositions(List<Cartesian> positions) {
        this.positions = positions;
    }

    public List<JulianDate> getTimes() {
        return this.times;
    }

    public void setTimes(List<JulianDate> times) {
        this.times = times;
    }
}
