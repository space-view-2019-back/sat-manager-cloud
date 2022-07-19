package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssistSensorData {

    private String starSensor;
    private String Q4;
    private String Q1;
    private String Q2;
    private String Q3;
}
