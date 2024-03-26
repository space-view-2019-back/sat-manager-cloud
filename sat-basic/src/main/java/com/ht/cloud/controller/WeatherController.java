package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.vo.WeatherInfo;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 天气
 */
@Slf4j
@RestController
@RequestMapping("weather")
public class WeatherController {


    @Autowired
    private IRedisService redisService;

    @SaCheckPermission(value = {"transitInformation:display", "screen:screen"}, mode = SaMode.OR)
    @PostMapping("/info")
    public CommonResponse<WeatherInfo> weatherInfo() {
        Object redisObj = redisService.get(RedisGlobalConstant.STRING_SMC_COMMON_WEATHER_INFO);
        if(ObjectUtil.isNull(redisObj)){
            return weatherInfo();
        }
        WeatherInfo weatherInfo = JacksonUtil.parseObject(redisObj.toString(), WeatherInfo.class);
        return CommonResponse.success(weatherInfo);
    }

    public void  refreshWeatherInfo() {
        /*数据来源 https://caiyunapp.com/api/weather#api*/
        try {
            String getJson = HttpUtil.get("https://api.caiyunapp.com/v2.6/B6NIgXaZghw5omEx/113.939453,22.525267/realtime", 3000);
            if (StrUtil.isNotBlank(getJson)) {
                JSONObject realtimeObj = JSONObject.parseObject(getJson).getJSONObject("result").getJSONObject("realtime");
                WeatherInfo weather = new WeatherInfo(realtimeObj.getString("skycon"), realtimeObj.getString("temperature"));
                String weatherInfo = JacksonUtil.toJsonString(weather);
                redisService.set(RedisGlobalConstant.STRING_SMC_COMMON_WEATHER_INFO, weatherInfo, 30 * 60L);
                log.info("更新天气信息{}", weatherInfo);
            }
        }catch (Exception e){
            log.error("更新天气信息失败",e);
        }

    }

}