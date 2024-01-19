package com.ht.cloud.utils;

import cn.dev33.satoken.stp.StpUtil;
import com.ht.cloud.model.entity.SUser;
import jakarta.servlet.http.HttpServletRequest;

/**
 * @program: sat-manager-cloud
 * @description: sa-token工具类
 * @author: JiachengLai
 * @create: 2022-06-13
 **/

public class ExtendedStpUtil {
    public static String getToken(HttpServletRequest request) {
        return request.getHeader("Authorization");
    }

    /**
     * 获取当前登录用户的用户信息
     */
    public static SUser getUserInfo(Object loginId) {
        return (SUser) cn.dev33.satoken.stp.StpUtil.getSessionByLoginId(loginId).getDataMap().get("userInfo");
    }

    public static SUser getLoginInfo() {
        return (SUser) StpUtil.getSessionByLoginId(StpUtil.getLoginIdAsLong()).getDataMap().get("userInfo");
    }
}
