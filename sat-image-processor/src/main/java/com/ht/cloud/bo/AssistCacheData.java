package com.ht.cloud.bo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class AssistCacheData {

    private List<CameraData> cameraDataList = new ArrayList<>();

    private List<GnssData> gnssDataList = new ArrayList<>();

    private List<SensorData> sensorADataList = new ArrayList<>();

    private List<SensorData> sensorBDataList = new ArrayList<>();

    private List<AttitudeData> attitudeDataList = new ArrayList<>();
}
