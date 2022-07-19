package com.ht.cloud.bo.excel;


import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class HnGnssData {
        private String UTC_total_second;
        private String UTC_total_ms;
        private String satelliteX;
        private String satelliteY;
        private String satelliteZ;
        private String satelliteVelX;
        private String satelliteVelY;
        private String satelliteVelZ;
        private String position_type;
        private String semi_major_axis;
        private String eccentricity;
        private String inclination;
        private String ascending_node;
        private String argument_perigee;
        private String mean_anomaly;
}
