package com.ht.cloud.bo;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @program: sat-manager-cloud
 * @description: Oauth2获取Token返回信息封装
 * @author: JiachengLai
 * @create: 2021-04-16
 **/
@Data
@EqualsAndHashCode(callSuper = false)
@Builder
public class Oauth2Token {
    /**
     * 访问令牌
     */
    private String token;

    /**
     * 刷新令牌
     */
    private String refreshToken;

    /**
     * 访问令牌头前缀
     */
    private String tokenHead;

    /**
     * 有效时间（秒）
     */
    private int expiresIn;
}
