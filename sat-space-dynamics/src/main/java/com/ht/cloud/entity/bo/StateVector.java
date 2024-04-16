package com.ht.cloud.entity.bo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 代表一个物体在三维空间中的状态向量，包含位置和速度信息。
 * @author: JiachengLai
 * @create: 2024-03-17
 **/
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class StateVector {

    /**
     * UTC
     */
    private LocalDateTime utcTime;

    /**
     * Object Position Vector X component.
     */
    private Double x;

    /**
     * Object Position Vector Y component.
     */
    private Double y;

    /**
     * Object Position Vector Z component.
     */
    private Double z;

    /**
     * Object Velocity Vector X component.
     */
    @JsonProperty("xDot")
    private Double xDot;

    /**
     * Object Velocity Vector Y component.
     */
    @JsonProperty("yDot")
    private Double yDot;

    /**
     * Object Velocity Vector Z component.
     */
    @JsonProperty("zDot")
    private Double zDot;

}
