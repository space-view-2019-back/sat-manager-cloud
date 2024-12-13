package com.ht.cloud.service.impl;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IGateWayService;
import com.ht.cloud.utils.HttpUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-07
 */
@Service
public class GatewayServiceImplI implements IGateWayService {

    @Autowired
    private IDEnumerateService enumerateService;

    @Override
    public CommonResponse<Object> notifyDataTransmissionTaskEnd(Long dataTransmissionId) {
        String backendUrl = enumerateService.getByLabel("BACKEND_URL").getValue() + "/sat-information/dataTransmission/end/notify";
        Map<String, String> paramsMap = new HashMap<>();
        paramsMap.put("dataTransmissionId", dataTransmissionId.toString());
        paramsMap.put("stopInsQueue", Boolean.TRUE.toString());
        return (CommonResponse<Object>) HttpUtil.requestByGateway(
                HttpUtil.RequestType.POST_FORM,
                backendUrl,
                JacksonUtil.toJsonString(paramsMap),
                null);
    }

    @Override
    public CommonResponse<Object> notifyTelemetryPlanStart(Long satelliteId) {
        String backendUrl = enumerateService.getByLabel("BACKEND_URL").getValue() + "/sat-information/provider/notify/telemetryPlan/start";
        Map<String, String> paramsMap = new HashMap<>();
        paramsMap.put("satelliteId", satelliteId.toString());
        return (CommonResponse<Object>) HttpUtil.requestByGateway(
                HttpUtil.RequestType.POST_FORM,
                backendUrl,
                JacksonUtil.toJsonString(paramsMap),
                null);
    }

    @Override
    public CommonResponse<Object> playBackObsDat(FramePlaybackConfig config) {
        String backendUrl = enumerateService.getByLabel("BACKEND_URL").getValue() + "/sat-telemetry-processing/telemetryFrame/playBackObsDat";
        return (CommonResponse<Object>) HttpUtil.requestByGateway(
                HttpUtil.RequestType.POST_JSON,
                backendUrl,
                JacksonUtil.toJsonString(config),
                null);
    }

    @Override
    public CommonResponse<Object> playBackString(FramePlaybackConfig config) {
        String backendUrl = enumerateService.getByLabel("BACKEND_URL").getValue() + "/sat-telemetry-processing/telemetryFrame/playBackByString";
        return (CommonResponse<Object>) HttpUtil.requestByGateway(
                HttpUtil.RequestType.POST_JSON,
                backendUrl,
                JacksonUtil.toJsonString(config),
                null);
    }

    @Override
    public CommonResponse<Object> playBackString(String backendUrl, FramePlaybackConfig config) {
        backendUrl = backendUrl + "/sat-telemetry-processing/telemetryFrame/playBackByString";
        return (CommonResponse<Object>) HttpUtil.requestByGateway(
                HttpUtil.RequestType.POST_JSON,
                backendUrl,
                JacksonUtil.toJsonString(config),
                null);
    }
}
