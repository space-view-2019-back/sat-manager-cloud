package com.ht.cloud.bo;

import java.math.BigDecimal;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SensorBData extends BaseData {

    private String sensorB_second;
    private String sensorB_ms;
    private String sensorB_q4;
    private String sensorB_q1;
    private String sensorB_q2;
    private String sensorB_q3;
    private String sensorB_effect;

    @Override
    public BigDecimal getLastTime() {
        // TODO Auto-generated method stub
        return new BigDecimal(sensorB_second);
    }
}
