package com.ht.cloud.utils;

import cn.hutool.core.util.StrUtil;
import com.ht.cloud.constant.AuthConstant;
import com.ht.cloud.entity.SUser;
import com.nimbusds.jose.JWSObject;

import javax.servlet.http.HttpServletRequest;
import java.text.ParseException;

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
        String token = request.getHeader(AuthConstant.JWT_TOKEN_HEADER);
        if (StrUtil.isEmpty(token)) {
            return null;
        }
        /* 若用户登录直接放行 */
        String realToken = token.replace(AuthConstant.JWT_TOKEN_PREFIX, "");
        JWSObject jwsObject = null;
        try {
            jwsObject = JWSObject.parse(realToken);
        } catch (ParseException e) {
            e.printStackTrace();
        }
        String userStr = jwsObject.getPayload().toString();
        return JacksonUtil.parseObject(userStr, SUser.class);
    }
}
