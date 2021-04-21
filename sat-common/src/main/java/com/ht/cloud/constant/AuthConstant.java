package com.ht.cloud.constant;

/**
 * @program: sat-manager-cloud
 * @description: 权限相关常量定义
 * @author: JiachengLai
 * @create: 2021-04-16
 **/
public class AuthConstant {

    /**
     * ClientID
     */
    public static final String CLIENT_ID = "sat-manager";

    /**
     * Client秘钥
     */
    public static final String CLIENT_SECRET = "123456";

    /**
     * 秘钥库秘钥
     */
    public static final String KEY_STORE_SECRET = "123456";

    /**
     * RAS 别名为jwt的密钥
     */
    public static final String JWT_KEY_PAIR_ALIAS = "jwt";

    /**
     * RAS 别名为jwt秘钥口令
     */
    public static final String JWT_KEY_PAIR_SECRET = "jwt123456";

    /**
     * JWT存储权限前缀
     */
    public static final String AUTHORITY_PREFIX = "ROLE_";

    /**
     * JWT存储权限属性
     */
    public static final String AUTHORITY_CLAIM_NAME = "authorities";

    /**
     * 认证信息Http请求头
     */
    public static final String JWT_TOKEN_HEADER = "Authorization";

    /**
     * JWT令牌前缀
     */
    public static final String JWT_TOKEN_PREFIX = "bearer ";

    /**
     * 用户信息Http请求头
     */
    public static final String USER_TOKEN_HEADER = "user";

}
