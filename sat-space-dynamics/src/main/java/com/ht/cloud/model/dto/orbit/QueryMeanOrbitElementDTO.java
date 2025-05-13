package com.ht.cloud.model.dto.orbit;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data

public class QueryMeanOrbitElementDTO{

    /**
     * 卫星ID集合
     */
    @NotEmpty
    private List<Long> satelliteIds ;

}
