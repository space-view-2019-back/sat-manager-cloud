package com.ht.cloud.model.vo;

import com.ht.cloud.controller.GnssOrbitDeterminateController;
import com.ht.cloud.model.bo.GnssPvtData;
import com.ht.cloud.model.entity.BTle;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: GNSS预报结果
 * @author: JiachengLai
 * @create: 2024-04-11
 **/
@Data
public class GnssPredictResultVO {

    /**
     * 算法输入的GNSSDataList
     */
    private List<GnssPvtData> inputGnssPvtDataList;

    /**
     * 算法输入的GNSS信息
     */
    private InputGnssInfo inputGnssInfo;

    /**
     * 算法输入的TLE数据
     */
    private BTle tle;

    /**
     * 算法输出的预测结果
     */
    private List<GnssOrbitDeterminateController.PredictSatelliteState> predictSatelliteStates;

    /**
     * 推演数据回测与向后推导指定时间与现有GNSS数据进行比对结果
     */
    List<GnssOrbitDeterminateController.PredictSatelliteStateDifference> predictSatelliteStateDifferences;

    public void setInputGnssPvtDataList(List<GnssPvtData> inputGnssDataList) {
        this.inputGnssPvtDataList = inputGnssDataList;

        InputGnssInfo inputGnssInfo = new InputGnssInfo();
        int total = inputGnssDataList.size();
        inputGnssInfo.setStartTime(inputGnssDataList.get(0).getSatelliteTime());
        inputGnssInfo.setEndTime(inputGnssDataList.get(total - 1).getSatelliteTime());
        inputGnssInfo.setTotal((long) total);
        long right = inputGnssDataList.stream().filter(GnssPvtData::getDataCompliantFlag).count();
        inputGnssInfo.setRight(right);
        inputGnssInfo.setError(total - right);
        this.inputGnssInfo = inputGnssInfo;
    }

    @Data
    public static class InputGnssInfo {
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Long total;
        private Long right;
        private Long error;
    }
}
