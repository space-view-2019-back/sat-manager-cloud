package com.ht.cloud.vo;

import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackageData;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧解析结果
 * @author: JiachengLai
 * @create: 2023-06-07
 **/

@Data
@AllArgsConstructor
public class FrameUnpackResult {
    private BFrameData frameData;
    private List<BPackageData> packageDataList;
    private List<BPackageData> delayedPackageDataList;

    public FrameUnpackResult(List<BPackageData> packageDataList, List<BPackageData> delayedPackageDataList) {
        this.packageDataList = packageDataList;
        this.delayedPackageDataList = delayedPackageDataList;
    }

    public List<BPackageData> getAllDataList() {
        return Stream.concat(packageDataList.stream(), delayedPackageDataList.stream())
                .collect(Collectors.toList());
    }
}
