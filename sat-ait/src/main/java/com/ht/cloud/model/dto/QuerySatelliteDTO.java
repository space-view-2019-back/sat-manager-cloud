package com.ht.cloud.model.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.io.Serializable;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QuerySatelliteDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */

    @NotEmpty(message = "卫星ID必传")
    private String satelliteId;

}
