package com.ht.cloud.model.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AitPkgData {

    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 包代号
     */
    private String pckCode;

}
