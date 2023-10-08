package com.ht.cloud.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Oauth2.0 授权模式
 */
@Getter
@AllArgsConstructor
public enum OauthGrantType {
    // 授权码模式
    AUTHORIZATION_CODE("authorization_code"),
    // 密码模式
    PASSWORD("password"),
    // 客户端模式
    CLIENT_CREDENTIALS("client_credentials"),
    // 简化模式
    IMPLICIT("implicit"),
    // 刷新access_token
    REFRESH_TOKEN("refresh_token");

    private String grantType;
}
