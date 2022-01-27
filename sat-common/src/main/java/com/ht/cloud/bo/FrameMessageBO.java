package com.ht.cloud.bo;

import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BParamData;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 遥测数据MQ信息对象体
 * @author: JiachengLai
 * @create: 2022-01-27
 **/

@Data
@AllArgsConstructor
@NoArgsConstructor
public class FrameMessageBO {
    private BFrameData frameData;

    private List<BParamData> paramDataList;
}
