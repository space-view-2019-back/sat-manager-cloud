package com.ht.cloud.model.vo;

import com.ht.cloud.gnss.entity.bo.ForecastStateVector;
import com.ht.cloud.gnss.entity.bo.ForecastStateVectorDifference;
import com.ht.cloud.gnss.entity.bo.GnssData;
import lombok.Data;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: GNSS预报结果
 * @author: JiachengLai
 * @create: 2024-04-11
 **/
@Data
public class GnssForecastResultVO {

    /**
     * 算法输入的GNSSDataList
     */
    private List<GnssData> inputGnssDataList;

    /**
     * 算法输出的预测结果
     */
    private List<ForecastStateVector> forecastStateVectorList;

    /**
     * 推演数据回测与向后推导指定时间与现有GNSS数据进行比对结果
     */
    List<ForecastStateVectorDifference> forecastStateVectorDifferentList;
}
