package com.ht.cloud.service.impl;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.service.IGateWayService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;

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

    private final String token = "qxsjAdmin@2021";
    private final String gateWayUrl = "https://backend.satmanager.qxsjcloud.com";
    // private final String gateWayUrl = "http://127.0.0.1:7000";

    @Override
    public CommonResponse<Object> notifyDataTransmissionTaskEnd(Long dataTransmissionId) {
        String url = String.format("%s/sat-information/dataTransmission/end/notify", this.gateWayUrl);

        MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
        map.add("dataTransmissionId", dataTransmissionId.toString());
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", token);
        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(map, headers);

        RestTemplate restTemplate = new RestTemplate();
        return restTemplate.postForObject(url, request, CommonResponse.class);
    }

    @Override
    public CommonResponse<Object> notifyTelemetryPlanStart(Long satelliteId) {
        String url = String.format("%s/sat-information/provider/notify/telemetryPlan/start", this.gateWayUrl);

        MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
        map.add("satelliteId", satelliteId.toString());
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", token);
        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(map, headers);

        RestTemplate restTemplate = new RestTemplate();
        return restTemplate.postForObject(url, request, CommonResponse.class);
    }

    @Override
    public CommonResponse<Object> playBackObsDat(FramePlayBackConfig config) {
        String url = String.format("%s/sat-telemetry/telemetryFrame/playBackObsDat", this.gateWayUrl);


        HttpHeaders headers = new HttpHeaders();
        MediaType mediaType = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(mediaType);
        headers.add("Authorization", token);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());
        HttpEntity<String> formEntity = new HttpEntity<>(JacksonUtil.toJsonString(config), headers);

        return new RestTemplate().postForObject(url, formEntity, CommonResponse.class);
    }

    @Override
    public CommonResponse<Object> playBackString(Long satelliteId, String frameData, Long telemetryPlanId,
                                                 LocalDateTime insertTime, Integer interval,
                                                 Boolean needCorrectTime, Boolean needHealthCheck, Boolean needPushByWebSocket) {
        String url = String.format("%s/sat-telemetry/telemetryFrame/playBackByString", this.gateWayUrl);

        MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
        map.add("satelliteId", String.valueOf(satelliteId));
        map.add("frameData", frameData);
        map.add("telemetryPlanId", String.valueOf(telemetryPlanId));
        map.add("insertTime", DateUtil.formatByDefault(insertTime));
        map.add("interval", String.valueOf(interval));
        map.add("needCorrectTime", String.valueOf(needCorrectTime));
        map.add("needHealthCheck", String.valueOf(needHealthCheck));
        map.add("needPushByWebSocket", String.valueOf(needPushByWebSocket));

        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", token);
        HttpEntity<Object> request = new HttpEntity<>(map, headers);

        RestTemplate restTemplate = new RestTemplate();
        return restTemplate.postForObject(url, request, CommonResponse.class);
    }
}
