package com.ht.cloud.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotEmpty;
import java.io.Serializable;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = false)
public class QuerySatelliteDataDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */
    @NotEmpty(message = "卫星ID必传")
    private List<String>  satelliteIdList;

}
