package com.ht.cloud.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
public class ClientData {
    private static final long serialVersionUID = 1L;

    private Long stationId;
    private String stationName;
    private String provider;
    private Double longitude;
    private Double latitude;
    private Double altitude;
    private Double antennaAperture;
    private String manager;
    private String managerMobile;
    private Boolean status;
    private String description;
    private Boolean isPassing;
    private Double currentElevation;
    private List<Detail> details;
}
