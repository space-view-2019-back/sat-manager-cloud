package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.entity.BParamData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class TelemetryUtil {
    public static Map<String, String> convertParamDataRedisMap(List<BParamData> paramDatas) {
        if (CollectionUtil.isEmpty(paramDatas)) {
            return new HashMap<>();
        }
        return paramDatas.stream()
                .collect(Collectors.toMap(
                        e -> e.getParamId().toString(),
                        JacksonUtil::toJsonString,
                        (e1, e2) -> e2));
    }

    public static boolean isSuccessBinFrame(String frame, String reg) {
        return RegexUtil.test(frame, reg);
    }
}
