package com.ht.cloud.utils;


import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat_manager
 * @description: Http请求工具类
 * @author: JiachengLai
 * @create: 2020-05-27
 **/

public class HttpUtil extends cn.hutool.http.HttpUtil {

    public static final String SYSTEM_ADMIN_KEY = "qxsjAdmin@2022";

    private static final String SYSTEM_KEY;

    static {
        /* 生成系统内置秘钥 */
        String rsaPubKey = ResourceUtil.readUtf8Str("pub.key");
        rsaPubKey = RSAUtil.extractPKCS8(rsaPubKey);
        SYSTEM_KEY = RSAUtil.encryptToBin(SYSTEM_ADMIN_KEY, rsaPubKey);
    }

    /**
     * 通过网关请求项目内接口
     *
     * @param requestType 请求类型
     * @param url         请求地址，例如：http://127.0.0.1:7000/sat-telemetry-statistics/telemetryFrame/playBackObsDat
     * @param paramsJson  入参,from-传Map<String, Object>的JSON json-传对象的JSON
     * @param clazz       返回对象的Class，如果确定不了可传null
     * @return HTTP响应的结果对象
     */
    public static Object requestByGateway(RequestType requestType, String url, String paramsJson, Class clazz) {


        // 创建一个 RestTemplate 实例
        RestTemplate restTemplate = new RestTemplate();

        /* 创建 HTTP 请求头，并设置 systemKey */
        HttpHeaders headers = new HttpHeaders();
        headers.set("systemKey", SYSTEM_KEY);

        // 创建请求体
        HttpEntity<Object> requestEntity = null;
        switch (requestType) {
            case GET -> throw new RuntimeException("不支持的方法 GET！");
            case POST_FORM -> {
                // 如果是 POST_FORM 请求，解析 JSON 并设置表单请求体
                Map<String, Object> formParams = JacksonUtil.parseObject(paramsJson, HashMap.class);
                // 将 HashMap 转换为 MultiValueMap
                MultiValueMap<String, Object> formParamsMultiValueMap = new LinkedMultiValueMap<>();
                for (Map.Entry<String, Object> entry : formParams.entrySet()) {
                    formParamsMultiValueMap.add(entry.getKey(), entry.getValue());
                }
                requestEntity = new HttpEntity<>(formParamsMultiValueMap, headers);
            }
            case POST_JSON -> {
                // 如果是 POST_JSON 请求，设置 JSON 请求头和请求体
                headers.setContentType(MediaType.APPLICATION_JSON);
                requestEntity = new HttpEntity<>(paramsJson, headers);
            }
        }

        // 执行 HTTP 请求
        ResponseEntity<String> responseEntity = restTemplate.exchange(url, requestType.getMethodType(), requestEntity, String.class);

        // 获取响应体
        String response = responseEntity.getBody();

        /* 如果不确定返回对象的类型 */
        if (ObjectUtil.isNull(clazz)) {
            clazz = String.class;
        }

        /* 处理void类型响应 */
        if (StrUtil.isEmpty(response)) {
            return null;
        }

        /* 处理响应是CommonResponse的情况 */
        if (CommonResponse.testJson(response)) {
            return JacksonUtil.parseObject(response, CommonResponse.class);
        }

        /* 处理响应是其他对象的情况 */
        return JacksonUtil.parseObject(response, clazz);
    }

    @Getter
    @AllArgsConstructor
    public enum RequestType {
        GET(1, "GET"),
        POST_FORM(2, "POST_FORM"),
        POST_JSON(3, "POST_JSON");

        private final Integer type;
        private final String description;

        public HttpMethod getMethodType() {
            switch (this) {
                case GET -> {
                    return HttpMethod.GET;
                }
                case POST_FORM, POST_JSON -> {
                    return HttpMethod.POST;
                }
                default -> throw new RuntimeException("不支持的请求类型:" + this.getDescription());
            }
        }
    }
}
