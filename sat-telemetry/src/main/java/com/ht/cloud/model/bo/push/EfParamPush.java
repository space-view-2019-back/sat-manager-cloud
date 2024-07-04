package com.ht.cloud.model.bo.push;


import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.Sm4Util;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EfParamPush {

    private String satelliteIdentify;

    private String satelliteTime;

    private List<EfParamPushDetail> paramList;

    public EfParamPush(String satelliteIdentify, String satelliteTime) {
        this.satelliteIdentify = satelliteIdentify;
        this.satelliteTime = satelliteTime;
        this.paramList = new ArrayList<>();
    }

    public Map<String, String> aesData() {
        Map<String, String> paramMap = new HashMap<>();
        paramMap.put("data", Sm4Util.encrypt(JacksonUtil.toJsonString(this)));
        return paramMap;
    }
}
