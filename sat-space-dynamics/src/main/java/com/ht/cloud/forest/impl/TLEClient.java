package com.ht.cloud.forest.impl;

import com.dtflys.forest.annotation.*;
import com.ht.cloud.forest.entity.dto.SpaceTrackLoginDTO;
import com.ht.cloud.forest.interceptor.CookieInterceptor;

import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 两行数爬取请求客户端
 * @author: JiachengLai
 * @create: 2024-03-08
 **/
@BaseRequest(interceptor = CookieInterceptor.class)
public interface TLEClient {

    /**
     * Celestrak
     */
    @Get("https://celestrak.com/NORAD/elements/gp.php?FORMAT=TLE&CATNR={catId}")
    String crawlFromCelestrak(@Var("catId") String catId);

    /**
     * 登录SpaceTrack
     */
    @Post("https://www.space-track.org/ajaxauth/login")
    String loginSpaceTrack(@Body SpaceTrackLoginDTO loginDTO);

    /**
     * SpaceTrack
     */
    @Get("https://www.space-track.org//basicspacedata/query/class/tle_latest/ORDINAL/1/NORAD_CAT_ID/{catIdArr}/predicates/OBJECT_NAME,TLE_LINE1,TLE_LINE2/")
    List<Map<String, String>> crawlFromSpaceTrack(@Var("catIdArr") String catIdArrStr);
}
