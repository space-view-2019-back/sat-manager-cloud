package com.ht.cloud.model.vo;

import com.ht.cloud.model.entity.BSatellite;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SatelliteTotalVo {

    /**
     * 卫星列表，展示滑动
     */
    private List<BSatellite> satelliteList;


    /**
     * 累计卫星数
     */
    private Integer totalCount;

    /**
     * 在轨卫星数
     */
    private Integer runCount;

    /**
     * 累计星时
     */
    private Long totalTime;

    /**
     * 在轨星时
     */
    private Long runTime;

}
