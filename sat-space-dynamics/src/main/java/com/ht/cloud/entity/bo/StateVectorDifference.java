package com.ht.cloud.entity.bo;

import com.ht.cloud.gnss.entity.bo.GnssData;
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
     * UTC+8
     */
    private LocalDateTime time;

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

    /**
     * 算法推演的卫星状态
     */
    private StateVector forecastStateVector;

    /**
     * 用于求差值的GNSS数据
     */
    private GnssData gnssData;

    public StateVectorDifference(StateVector stateVector, GnssData gnssData) {
        this.forecastStateVector = stateVector;
        this.gnssData = gnssData;
        this.time = gnssData.getGnssTime();
        this.utcTime = this.time.minusHours(8);

        double pos_error_x = stateVector.getX() - gnssData.ix;
        this.posX = pos_error_x / 1.e3;
        double pos_error_y = stateVector.getY() - gnssData.iy;
        this.posY = pos_error_y / 1.e3;
        double pos_error_z = stateVector.getZ() - gnssData.iz;
        this.posZ = pos_error_z / 1.e3;
        this.pos = Math.sqrt(Math.pow(this.posX, 2) + Math.pow(this.posY, 2) + Math.pow(this.posZ, 2));

        this.velX = stateVector.getXDot() - gnssData.ivx;
        this.velY = stateVector.getYDot() - gnssData.ivy;
        this.velZ = stateVector.getZDot() - gnssData.ivz;
        this.vel = Math.sqrt(Math.pow(this.velX, 2) + Math.pow(this.velY, 2) + Math.pow(this.velZ, 2));
    }
}
