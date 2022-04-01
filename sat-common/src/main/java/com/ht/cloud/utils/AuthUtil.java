package com.ht.cloud.utils;

import java.text.ParseException;

import javax.servlet.http.HttpServletRequest;

import com.ht.cloud.constant.AuthConstant;
import com.ht.cloud.entity.SUser;
import com.nimbusds.jose.JWSObject;

import cn.hutool.core.util.StrUtil;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-28
 **/

public class AuthUtil {

    /**
     * 根据JWT获取用户信息
     *
     * @param request 请求头
     * @return 用户对象，其中包含用户ID
     */
    public static SUser getUserInfo(HttpServletRequest request) {
        return getUserInfo(getUserToken(request));
    }
    
    public static String getUserToken(HttpServletRequest request) {
        String token = request.getHeader(AuthConstant.JWT_TOKEN_HEADER);
        if (StrUtil.isEmpty(token)) {
            return null;
        }
        /* 若用户登录直接放行 */
        return token.replace(AuthConstant.JWT_TOKEN_PREFIX, "");
    }
    
    /**
     * 根据Token获取用户信息
     * @param token 
     * @return 用户对象，其中包含用户ID
     */
    public static SUser getUserInfo(String token) {
        if(token == null) {
           return null; 
        }
        JWSObject jwsObject = null;
        try {
            jwsObject = JWSObject.parse(token);
        } catch (ParseException e) {
            e.printStackTrace();
        }
        String userStr = jwsObject.getPayload().toString();
        return JacksonUtil.parseObject(userStr, SUser.class);
    }
}
