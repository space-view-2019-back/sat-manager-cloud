package com.ht.cloud.utils;

import com.ht.cloud.entity.SUser;

import javax.servlet.http.HttpServletRequest;

/**
 * @program: sat-manager-cloud
 * @description: sa-token工具类
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

public class StpUtil extends cn.dev33.satoken.stp.StpUtil {
    public static String getToken(HttpServletRequest request) {
        return request.getHeader("Authorization");
    }

    /**
     * 获取当前登录用户的用户信息
     */
    public static SUser getUserInfo(Object loginId) {
        return (SUser) getSessionByLoginId(loginId).getDataMap().get("userInfo");
    }
}
