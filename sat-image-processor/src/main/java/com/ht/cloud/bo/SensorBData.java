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
    private BigDecimal sensorB_q4;
    private BigDecimal sensorB_q1;
    private BigDecimal sensorB_q2;
    private BigDecimal sensorB_q3;
    private String sensorB_effect;

    @Override
    public BigDecimal getImageTime() {
        // TODO Auto-generated method stub
        return new BigDecimal(sensorB_second);
    }
}
