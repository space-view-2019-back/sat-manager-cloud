package com.ht.cloud.utils;


import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ZipUtil;
import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import com.ht.cloud.bo.CommonResponse;
import lombok.AllArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;

/**
 * @program: sat_manager
 * @description: Http请求工具类
 * @author: JiachengLai
 * @create: 2020-05-27
 **/

public class HttpUtil extends cn.hutool.http.HttpUtil {

    public static final String SYSTEM_ADMIN_KEY = "qxsjAdmin@2022";

    /**
     * 通过网关请求项目内接口
     *
     * @param requestType 请求类型
     * @param url         请求地址，例如：http://127.0.0.1:7000/sat-telemetry/telemetryFrame/playBackObsDat
     * @param paramsJson  入参,from-传Map<String, Object>的JSON json-传对象的JSON
     * @param clazz       返回对象的Class，如果确定不了可传null
     */
    public static Object requestByGateway(RequestType requestType, String url, String paramsJson, Class clazz) {
        /* 生成系统内置秘钥 */
        String rsaPubKey = ResourceUtil.readUtf8Str("pub.key");
        rsaPubKey = RSAUtil.extractPKCS8(rsaPubKey);
        String systemKey = RSAUtil.encryptToBin(SYSTEM_ADMIN_KEY, rsaPubKey);

        String response = "";
        switch (requestType) {
            case GET:
                break;
            case POST_FORM:
                response = HttpRequest
                        .post(url)
                        .header("systemKey", systemKey)
                        .form((HashMap<String, Object>) JacksonUtil.parseObject(paramsJson, HashMap.class))
                        .execute()
                        .body();
                break;
            case POST_JSON:
                response = HttpRequest
                        .post(url)
                        .header("systemKey", systemKey)
                        .header(Header.CONTENT_TYPE, "application/json; charset=UTF-8")
                        .body(paramsJson)
                        .execute()
                        .body();
                break;
            default:
        }

        /* 如果不确定返回对象的类型 */
        if (ObjectUtil.isNull(clazz)) {
            clazz = String.class;
        }

        /* 处理void类型响应 */
        if (ObjectUtil.isNull(response)) {
            return null;
        }

        /* 处理响应是CommonResponse的情况 */
        if (CommonResponse.testJson(response)) {
            CommonResponse<?> commonResponse = JacksonUtil.parseObject(response, CommonResponse.class);
            /* 失败响应，直接返回 */
            if (!commonResponse.isStatus()) {
                return commonResponse;
            }
            /* 成功响应，判断是否gzip压缩过 */
            Object data = commonResponse.getInfo();
            if (commonResponse.isGzipped()) {
                byte[] gzipData = Base64.getDecoder().decode(data.toString());
                String dataJson = ZipUtil.unGzip(gzipData, StandardCharsets.UTF_8.displayName());
                return JacksonUtil.parseObject(dataJson, clazz);
            } else {
                return JacksonUtil.parseObject(JacksonUtil.toJsonString(data), clazz);
            }
        }

        /* 处理响应是其他对象的情况 */
        return JacksonUtil.parseObject(response, clazz);
    }

    @AllArgsConstructor
    public enum RequestType {
        GET(1, "GET"),
        POST_FORM(2, "POST_FORM"),
        POST_JSON(3, "POST_JSON");

        private Integer type;
        private String description;
    }
}
