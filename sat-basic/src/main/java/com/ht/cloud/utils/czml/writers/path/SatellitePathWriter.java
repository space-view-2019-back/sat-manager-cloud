package com.ht.cloud.utils.czml.writers.path;

import cesiumlanguagewriter.*;
import com.ht.cloud.utils.czml.util.JulianDateUtil;

import java.util.Arrays;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class SatellitePathWriter {
    private PathInfoProvider pathInfoProvider;

    public SatellitePathWriter() {
    }

    public void writeSatelliteOrbit(PacketCesiumWriter packetCesiumWriter) {
        PathCesiumWriter pathCesiumWriter = packetCesiumWriter.openPathProperty();
        pathCesiumWriter.writeShowProperty(this.pathInfoProvider.getShowProperty());
        pathCesiumWriter.writeWidthProperty(this.pathInfoProvider.getWidthProperty());
        pathCesiumWriter.writeResolutionProperty(this.pathInfoProvider.getResolutionProperty());
        PolylineMaterialCesiumWriter polylineMaterialCesiumWriter = pathCesiumWriter.openMaterialProperty();
        SolidColorMaterialCesiumWriter solidColorMaterialCesiumWriter = polylineMaterialCesiumWriter.openSolidColorProperty();
        ColorCesiumWriter colorCesiumWriter = solidColorMaterialCesiumWriter.openColorProperty();
        colorCesiumWriter.writeRgba(this.pathInfoProvider.getColorProperty());
        colorCesiumWriter.close();
        solidColorMaterialCesiumWriter.close();
        polylineMaterialCesiumWriter.close();
        DoubleCesiumWriter leadTimeWriter = pathCesiumWriter.openLeadTimeProperty();
        CesiumIntervalListWriter<DoubleCesiumWriter> leadTimeIntervalListWriter = leadTimeWriter.openMultipleIntervals();

        int orbitalTimeMinutes = this.pathInfoProvider.getOrbitalTimeMinutes();
        int orbitalTimeSeconds = orbitalTimeMinutes * 60;
        int leftOverMinutes = 1440 % orbitalTimeMinutes;
        int numberOfFullOrbits = Math.floorDiv(1440, orbitalTimeMinutes);
        JulianDate intervalStart = JulianDateUtil.fromDate(this.pathInfoProvider.getStartDate());
        JulianDate intervalEnd = intervalStart.addSeconds((double) (leftOverMinutes * 60));

        for (int i = 0; i < numberOfFullOrbits + 1; ++i) {
            DoubleCesiumWriter doubleCesiumWriter = (DoubleCesiumWriter) leadTimeIntervalListWriter.openInterval(intervalStart, intervalEnd);
            doubleCesiumWriter.writeNumber(Arrays.asList(intervalStart, intervalStart.addSeconds((double) orbitalTimeSeconds)), Arrays.asList((double) orbitalTimeSeconds, 0.0D), 0, 2);
            doubleCesiumWriter.close();
            intervalStart = intervalEnd;
            intervalEnd = intervalEnd.addSeconds((double) (orbitalTimeMinutes * 60));
        }

        leadTimeIntervalListWriter.close();
        leadTimeWriter.close();
        DoubleCesiumWriter trailTimeWriter = pathCesiumWriter.openTrailTimeProperty();
        CesiumIntervalListWriter<DoubleCesiumWriter> trailTimeIntervalListWriter = trailTimeWriter.openMultipleIntervals();
        intervalStart = JulianDateUtil.fromDate(this.pathInfoProvider.getStartDate());
        intervalEnd = intervalStart.addSeconds((double) (leftOverMinutes * 60));

        for (int i = 0; i < numberOfFullOrbits + 1; ++i) {
            DoubleCesiumWriter doubleCesiumWriter = (DoubleCesiumWriter) trailTimeIntervalListWriter.openInterval(intervalStart, intervalEnd);
            doubleCesiumWriter.writeNumber(Arrays.asList(intervalStart, intervalStart.addSeconds((double) orbitalTimeSeconds)), Arrays.asList(0.0D, (double) orbitalTimeSeconds), 0, 2);
            doubleCesiumWriter.close();
            intervalStart = intervalEnd;
            intervalEnd = intervalEnd.addSeconds((double) (orbitalTimeMinutes * 60));
        }

        trailTimeIntervalListWriter.close();
        trailTimeWriter.close();
        pathCesiumWriter.close();
    }

    public void setPathInfoProvider(PathInfoProvider pathInfoProvider) {
        this.pathInfoProvider = pathInfoProvider;
    }
}