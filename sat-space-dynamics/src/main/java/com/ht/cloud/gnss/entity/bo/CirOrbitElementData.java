package com.ht.cloud.gnss.entity.bo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 代表轨道元素中的CIR（经典摄动轨道根数）数据，包含瞬根CIR和平根CIR两种形式的数据。
 * @author: JiachengLai
 * @create: 2024-03-07
 **/
@Data
@AllArgsConstructor
public class CirOrbitElementData {

    /**
     * 瞬根CIR数据。它反映了某一瞬间天体在轨道上的实际位置和速度，
     * 对于精确的轨道确定和预测非常重要。
     */
    public CirData osculatingCirData;

    /**
     * 平根CIR数据。表示一段时间内天体轨道参数的平均值，
     * 用于描述天体的平均轨道元素。适用于长期轨道分析和规划。
     */
    public CirData meanCirData;

}
