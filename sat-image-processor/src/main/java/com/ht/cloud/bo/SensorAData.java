 package com.ht.cloud.bo;

import java.math.BigDecimal;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SensorAData extends BaseData {

    private String sensorA_second;
    private String sensorA_ms;
    private String sensorA_q4;
    private String sensorA_q1;
    private String sensorA_q2;
    private String sensorA_q3;
    private String sensorA_effect;
    
    @Override
    public BigDecimal getLastTime() {
         return new BigDecimal(sensorA_second);
    }

}
