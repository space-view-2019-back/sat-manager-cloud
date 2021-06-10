package com.ht.cloud.utils.czml.writers.position;

import cesiumlanguagewriter.*;
import com.ht.cloud.utils.czml.data.CartesianTimeList;
import com.ht.cloud.utils.czml.util.JulianDateUtil;


import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class SatellitePositionWriter {
    private PositionInfoProvider positionProvider;

    public SatellitePositionWriter() {
    }

    public void writeSatellitePositions(PacketCesiumWriter packetCesiumWriter) {
        CartesianTimeList cartesianTimeList = this.generateTimeList(this.positionProvider);
        PositionCesiumWriter positionCesiumWriter = packetCesiumWriter.openPositionProperty();
        positionCesiumWriter.writeInterpolationAlgorithm(CesiumInterpolationAlgorithm.LAGRANGE);
        positionCesiumWriter.writeInterpolationDegree(5);
        positionCesiumWriter.writeReferenceFrame("INERTIAL");
        positionCesiumWriter.writeCartesian(cartesianTimeList.getTimes(), cartesianTimeList.getPositions());
        positionCesiumWriter.close();
    }

    private CartesianTimeList generateTimeList(PositionInfoProvider positionProvider) {
        CartesianTimeList cartographicTimeList = new CartesianTimeList();
        List<JulianDate> positionTimes = new ArrayList();
        List<Cartesian> positions = new ArrayList();
        Date dateIterator = positionProvider.getStartDate();
        JulianDate julianDate = JulianDateUtil.fromDate(positionProvider.getStartDate());

        do {
            positions.add(new Cartesian(positionProvider.getX(dateIterator), positionProvider.getY(dateIterator), positionProvider.getZ(dateIterator)));
            positionTimes.add(julianDate);
            Calendar cal = Calendar.getInstance();
            cal.setTime(dateIterator);
            cal.add(13, positionProvider.getTimeStep());
            dateIterator = cal.getTime();
            julianDate = julianDate.addSeconds((double) positionProvider.getTimeStep());
        } while (dateIterator.before(positionProvider.getEndDate()));

        cartographicTimeList.setPositions(positions);
        cartographicTimeList.setTimes(positionTimes);
        return cartographicTimeList;
    }

    public void setPositionProvider(PositionInfoProvider positionProvider) {
        this.positionProvider = positionProvider;
    }
}
