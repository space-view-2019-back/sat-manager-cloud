package com.ht.cloud.bo;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.enums.DataBasesType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Objects;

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
