package com.ht.cloud.gnss.entity.bo;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @program: sat-manager-cloud
 * @description: 交点根数结构体，包含了交点的各种根数参数。
 * @author: JiachengLai
 * @create: 2024-03-07
 **/
@Data
@NoArgsConstructor
public class NodeCirElementData {
    /**
     * 地固系x轴坐标
     */
    public Double fx;

    /**
     * 地固系y轴坐标
     */
    public Double fy;

    /**
     * 地固系z轴坐标
     */
    public Double fz;

    /**
     * 地固系速度X轴分量
     */
    public Double fvx;

    /**
     * 地固系速度Y轴分量
     */
    public Double fvy;

    /**
     * 地固系速度Z轴分量
     */
    public Double fvz;

    /**
     * 交点处的地理经度（单位：弧度）
     */
    public Double lon;

    /**
     * 交点处的历元
     */
    public Double time;

    /**
     * 交点处的绝对定位时间整秒
     */
    public Long sec;

    /**
     * 检测到交点的数据索引
     */
    public Integer kID;

    /**
     * 交点处瞬根半长轴
     */
    public Double sma;

    /**
     * 交点处瞬根偏心率矢量X轴分量
     */
    public Double ex;

    /**
     * 交点处瞬根偏心率矢量Y轴分量
     */
    public Double ey;

    /**
     * 交点处瞬根倾角
     */
    public Double inc;

    /**
     * 交点处瞬根升交点赤经（单位：弧度）
     */
    public Double raan;

    /**
     * 交点处瞬根纬度幅角
     */
    public Double aol;

    /**
     * 交点处平根半长轴
     */
    public Double msma;

    /**
     * 交点处平根偏心率矢量X轴分量
     */
    public Double mex;

    /**
     * 交点处平根偏心率矢量Y轴分量
     */
    public Double mey;

    /**
     * 交点处平根倾角
     */
    public Double minc;

    /**
     * 交点处平根升交点赤经（单位：弧度）
     */
    public Double mraan;

    /**
     * 交点处平根纬度幅角
     */
    public Double maol;

    /**
     * 轨道周期（秒）
     */
    public Double orbPeriod;
}
