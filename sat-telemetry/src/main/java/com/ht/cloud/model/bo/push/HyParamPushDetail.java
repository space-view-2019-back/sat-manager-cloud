package com.ht.cloud.model.bo.push;


import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.telemetry.param.ProtocolParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HyParamPushDetail {

    private String paramCode;

    private String paramValue;

    public static HyParamPushDetail transEty(BParamData paramData) {
        return new HyParamPushDetail(paramData.getParaCode(), ProtocolParam.formatParamValue(paramData.getParamValue()).toString());
    }
}
