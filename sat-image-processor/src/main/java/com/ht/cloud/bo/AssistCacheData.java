 package com.ht.cloud.bo;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class AssistCacheData {

    private List<CameraData> cameraDataList = new ArrayList<>();

    private List<GnssData> gnssDataList = new ArrayList<>();

    private List<SensorAData> sensorADataList = new ArrayList<>();

//    private List<SensorBData> sensorBDataList = new ArrayList<>();

    private List<AttitudeData> attitudeDataList = new ArrayList<>();
}
