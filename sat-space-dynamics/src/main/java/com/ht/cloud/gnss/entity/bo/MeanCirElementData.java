package com.ht.cloud.gnss.entity.bo;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @program: sat-manager-cloud
 * @description: MeanCOEs类代表一个单轨平均根数结构体。它包含了轨道的基本参数，包括节点周期、半长轴、偏心率矢量、倾角以及其他与平根相关的平均值。
 * @author: JiachengLai
 * @create: 2024-03-07
 **/
@Data
@NoArgsConstructor
public class MeanCirElementData {

    /**
     * 平根的交点索引
     */
    public Integer ID;

    /**
     * 交点处的历元
     */
    public Double time;

    /**
     * 节点周期（单位：秒）
     */
    public Double Tj;

    /**
     * 瞬根单轨平均获得的半长轴平根（单位：米）
     */
    public Double smam;

    /**
     * 瞬根单轨平均获得的偏心率矢量X轴平根
     */
    public Double exm;

    /**
     * 瞬根单轨平均获得的偏心率矢量Y轴平根
     */
    public Double eym;

    /**
     * 瞬根单轨平均获得的倾角平根（单位：弧度）
     */
    public Double incm;

    /**
     * 平根单轨平均获得的半长轴平根（单位：米）
     */
    public Double mean_smam;

    /**
     * 平根单轨平均获得的偏心率矢量X轴平根
     */
    public Double mean_exm;

    /**
     * 平根单轨平均获得的偏心率矢量Y轴平根
     */
    public Double mean_eym;

    /**
     * 平根单轨平均获得的倾角平根（单位：弧度）
     */
    public Double mean_incm;

    /**
     * 交点处升交点赤经（单位：弧度）
     */
    public Double mean_raan;

    /**
     * 交点处纬度幅角（单位：弧度）
     */
    public Double mean_aol;
}
