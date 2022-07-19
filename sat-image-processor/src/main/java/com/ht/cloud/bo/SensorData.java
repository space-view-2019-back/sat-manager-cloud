package com.ht.cloud.bo;

import com.ht.cloud.util.BigDecimalUtil;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SensorData extends BaseData {

    protected String sensor_second;
    protected Integer sensor_ms;
    protected BigDecimal sensor_q4;
    protected BigDecimal sensor_q1;
    protected BigDecimal sensor_q2;
    protected BigDecimal sensor_q3;
    protected String sensor_effect;

    @Override
    public BigDecimal getImageTime() {
        switch (satellite) {
            case XMU1:
                return BigDecimal.valueOf(Long.valueOf(sensor_second)).add(BigDecimal.valueOf(sensor_ms * 0.001));
            case HN01:
            case HN02:
                return BigDecimalUtil.add(BigDecimal.valueOf(Long.valueOf(sensor_second)), BigDecimal.valueOf(sensor_ms * 0.00000001));
        }
        return BigDecimal.ZERO;
    }

}
