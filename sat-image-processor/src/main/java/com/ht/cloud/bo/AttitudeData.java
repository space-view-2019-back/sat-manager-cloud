package com.ht.cloud.bo;

import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AttitudeData extends BaseData {

    private String satellite_second;
    private String satellite_ms;
    private String angularVelX;
    private String angularVelY;
    private String angularVelZ;
    private String angularVelS;
    private String roll;
    private String pitch;
    private String yaw;
    private String rollVel;
    private String pitchVel;
    private String yawVel;
    private String attitude_mode;
    
    @Override
    public BigDecimal getImageTime() {
         return new BigDecimal(satellite_second);
    }

}
