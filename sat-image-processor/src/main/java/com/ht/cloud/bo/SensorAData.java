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
    private Integer sensorA_ms;
    private BigDecimal sensorA_q4;
    private BigDecimal sensorA_q1;
    private BigDecimal sensorA_q2;
    private BigDecimal sensorA_q3;
    private String sensorA_effect;
    
    @Override
    public BigDecimal getImageTime() {
         return BigDecimal.valueOf(Long.valueOf(sensorA_second)).add(BigDecimal.valueOf(sensorA_ms*0.001));
    }

}
