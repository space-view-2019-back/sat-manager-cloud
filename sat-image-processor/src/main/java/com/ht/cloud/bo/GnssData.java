package com.ht.cloud.bo;


import java.math.BigDecimal;

import org.springframework.data.annotation.Transient;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper=false)
public class GnssData extends BaseData{

    private String cameraR_pushT;
    private String cameraL_pushT;
    private String UTC_total_second;
    private String UTC_total_ms;
    private String satelliteX;
    private String satelliteY;
    private String satelliteZ;
    private String satelliteVelX;
    private String satelliteVelY;
    private String satelliteVelZ;
    private String semimajor_axis;
    private String eccentricity;
    private String inclination;
    private String ascending_node;
    private String argument_perigee;
    private String mean_anomaly;
    private String position_type;
    private String imageR_longitude;
    private String imageR_latitude;
    private String imageL_longitude;
    private String imageL_latitude;
    @Transient
    private String checkKey;
    
    @Override
    public BigDecimal getLastTime() {
         return new BigDecimal(UTC_total_second+ Long.valueOf(UTC_total_ms) *0.001);
    }
}
