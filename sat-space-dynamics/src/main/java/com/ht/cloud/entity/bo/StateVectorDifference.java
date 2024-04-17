package com.ht.cloud.entity.bo;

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
public class StateVectorDifference {

    /**
     * UTC
     */
    private LocalDateTime utcTime;

    /**
     * Object Position Vector X component.
     */
    private Double posX;

    /**
     * Object Position Vector Y component.
     */
    private Double posY;

    /**
     * Object Position Vector Z component.
     */
    private Double posZ;

    /**
     * Object Position Vector.
     */
    private Double pos;

    /**
     * Object Velocity Vector X component.
     */
    private Double velX;

    /**
     * Object Velocity Vector Y component.
     */
    private Double velY;

    /**
     * Object Velocity Vector Z component.
     */
    private Double velZ;

    /**
     * Object Velocity Vector.
     */
    private Double vel;

}
