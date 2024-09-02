package com.ht.cloud.utils;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpUtil;
import cn.hutool.http.Method;
import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.model.dto.PushObsAisDto;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

@Slf4j
public class QxSatHttpUtil {
    private static final int MAX_REQ_SIZE = 3;
    private static String TOKEN = "";
    private static int REQ_SIZE = 0;

    public static void initToken(Map<String, String> paramMap) {
        String responseRet = doPostJson(Boolean.TRUE, paramMap.get("host") + "sat-basic/user/login", paramMap);
        JSONObject jsonObject = JSONObject.parseObject(responseRet);
        Boolean status = jsonObject.getBoolean("status");
        if (!status || REQ_SIZE > MAX_REQ_SIZE) {
            REQ_SIZE++;
            log.error("QX 交互账号初始化失败");
        }
        TOKEN = jsonObject.getJSONObject("info").getString("token");
        log.info("QX token 初始化");
    }

    public static String doPostJson(boolean isLogin, String urlString, Object paramObj) {
        HttpRequest httpRequest = HttpUtil.createRequest(Method.POST, urlString);
        String body = JacksonUtil.toJsonString(paramObj);
        httpRequest.body(body, "application/json");
        if (!isLogin) {
            httpRequest.header("Authorization", TOKEN);
        }
        httpRequest.setConnectionTimeout(2000);
        return httpRequest.execute().body();
    }

    public static String doPostIng(Map<String, String> paramMap, String urlString, Object paramObj) {
        initToken(paramMap);
        return doPostJson(Boolean.FALSE, paramMap.get("host") + urlString, paramObj);
    }

    public static void pushAisData(Map<String, String> paramMap, PushObsAisDto pushObsAisDto) {
        doPostIng(paramMap, "sat-ais-monitor/aisData/pushByObs", pushObsAisDto);
    }

}
