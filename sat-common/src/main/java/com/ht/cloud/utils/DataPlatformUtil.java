package com.ht.cloud.utils;

import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;


@Slf4j
public class DataPlatformUtil {
    private static String TOKEN = StrUtil.EMPTY;
    private static String REQ_URL = "https://backend.qxsjcloud.com";
    public static String getToken() {
        //数据平台内置签名
        String sign = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJ1c2VyX25hbWUiOiJ0ZXN0Iiwic2NvcGUiOlsiYWxsIl0sImlkIjoxLCJleHAiOjE2NDY5NjY0NTksImF1dGhvcml0aWVzIjpbIjEiXSwianRpIjoiMzVkYThhMjYtMDE4OC00NzI1LThmMjctMWU0NWZkOGY0MzY2IiwiY2xpZW50X2lkIjoic2F0LW1hbmFnZXIifQ.X1wLwOCMIXNT3Fivi8oUWbQRF0IL3fsYH";
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("username", "sat_admin");
        userInfo.put("isAdmin", true);
        userInfo.put("nickName", "sat_admin");

        Map<String, Object> paramMap = new HashMap<>();
        paramMap.put("userInfo", JacksonUtil.toJsonString(userInfo));
        paramMap.put("sign", sign);
        paramMap.put("grant_type", "other_platfrom");
        paramMap.put("client_id", "sat_manager");
        paramMap.put("client_secret", "sat_secret");
        try {
            String reqRet = HttpUtil.post(REQ_URL+"/oauth/token", paramMap);
            JSONObject jsonObj = JSONObject.parseObject(reqRet);
            return jsonObj.getJSONObject("info").getString("token");
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
        return StrUtil.EMPTY;
    }


    public static void initToken() {
        if(StrUtil.isEmpty(TOKEN)){
            TOKEN = getToken();
        }
    }

    public static void playAis(String obsPath,Long satelliteId) {
        Map<String, Object> paramMap = new HashMap<>();
        paramMap.put("path", obsPath);
        paramMap.put("satelliteId", satelliteId);
        initToken();
        HttpRequest.post(REQ_URL+"/ais/data/playbackByObs").header(Header.AUTHORIZATION, TOKEN)
                .form(paramMap).execute().body();
    }

}