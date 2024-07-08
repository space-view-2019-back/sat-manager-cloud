package com.ht.cloud.gnss.entity.bo;

import com.ht.cloud.entity.bo.StateVectorDifference;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 表示预报状态向量的类，用于描述物体在预报时间差值内的位移和速度差异。
 * @author: JiachengLai
 * @create: 2024-04-08
 **/
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class ForecastStateVectorDifference {
    /**
     * 预报时间点（UTC+8）
     */
    private LocalDateTime time;

    /**
     * 数据时间点（UTC）
     */
    private LocalDateTime utcTime;

    /**
     * SOFA算法预测出的卫星状态
     */
    private StateVectorDifference sofaStateVectorDifference;

    /**
     * TLE预测出的卫星状态
     */
    private StateVectorDifference tleStateVectorDifference;

    public ForecastStateVectorDifference setTime(LocalDateTime time) {
        this.time = time;
        this.utcTime = time.minusHours(8);
        return this;
    }

    public ForecastStateVectorDifference setUtcTime(LocalDateTime utcTime) {
        this.utcTime = utcTime;
        this.time = utcTime.plusHours(8);
        return this;
    }
}
