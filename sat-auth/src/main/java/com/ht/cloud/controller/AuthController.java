package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.Oauth2Token;
import com.ht.cloud.constant.AuthConstant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.common.OAuth2AccessToken;
import org.springframework.security.oauth2.provider.endpoint.TokenEndpoint;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 自定义Oauth2获取令牌接口, 认证中心登录认证
 * @author: JiachengLai
 * @create: 2021-04-16
 **/
@RestController
@RequestMapping("/oauth")
public class AuthController {

    @Autowired
    private TokenEndpoint tokenEndpoint;

    /**
     * Oauth2获取token
     * parameters:
     * -grant_type 授权模式
     * -client_id Oauth2客户端ID
     * -client_secret Oauth2客户端秘钥
     * -refresh_token 刷新token
     * -username 登录用户名
     * -password 登录密码
     */
    @RequestMapping(value = "/token", method = RequestMethod.POST)
    public CommonResponse<Oauth2Token> postAccessToken(Principal principal, @RequestParam Map<String, String> parameters) throws HttpRequestMethodNotSupportedException {
        OAuth2AccessToken oAuth2AccessToken;
        try {
            oAuth2AccessToken = tokenEndpoint.postAccessToken(principal, parameters).getBody();
        } catch (Exception e) {
            return CommonResponse.error("用户名或密码错误!");
        }

        Oauth2Token oauth2TokenDto = Oauth2Token.builder()
                .token(oAuth2AccessToken.getValue())
                .refreshToken(oAuth2AccessToken.getRefreshToken().getValue())
                .expiresIn(oAuth2AccessToken.getExpiresIn())
                .tokenHead(AuthConstant.JWT_TOKEN_PREFIX).build();

        return CommonResponse.success(oauth2TokenDto);
    }
}
