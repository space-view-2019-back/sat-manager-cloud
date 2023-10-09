package com.ht.cloud.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.security.Key;

@Slf4j
public class AitUtil {

    /**
     * 用于签名验证的Base64编码的密钥字符串
     */
    private final static String BASE64_SECURITY = Base64Util.encodeToString("SailMI".getBytes(StandardCharsets.UTF_8), false);

    public static void main(String[] args) {
        String jwt = "eyJ0eXAiOiJKc29uV2ViVG9rZW4iLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJpc3N1c2VyIiwiYXVkIjoiYXVkaWVuY2UiLCJpYXQiOjE2OTY3NTczODYsInRlbmFudF9pZCI6IjAwMDAwMCIsInJvbGVfbmFtZSI6IiIsInVzZXJfY29kZSI6IjgzMTg3MDc1NjczMzQxOTUyMDAiLCJ1c2VyX2lkIjoiIiwidG9rZW5fdHlwZSI6ImFjY2Vzc190b2tlbiIsImVudGVycHJpc2VfaWQiOiIwMDAwMDAiLCJhY2NvdW50Ijoi572X5rabIiwiY2xpZW50X2lkIjoiQVRQV2ViQ2xpZW50X0RFU0siLCJleHAiOjE2OTg1NTczODYsIm5iZiI6MTY5Njc1NzM4Nn0.g1SEGT6itqqj_KrVjCjD59A8uC0if-1A2_PIWSBa6DA";
        // Get the claims from the JWS object
        parseJWT(jwt);
    }

    /**
     * 解析并验证给定的JSON Web Token (JWT)。
     *
     * @param jsonWebToken 需要解析和验证的JWT字符串
     * @return 返回Claims对象，其中包含JWT的负载（claims）
     */
    public static String parseJWT(String jsonWebToken) {
        try {
            // 将Base64编码的字符串解码为byte数组
            byte[] decodedKey = Base64Util.decode(BASE64_SECURITY);
            // 使用解码的密钥创建一个Key对象
            Key key = Keys.hmacShaKeyFor(decodedKey);
            // 构建JwtParser对象，并设置签名密钥
            JwtParser parser = Jwts.parser().setSigningKey(key).build();
            // 解析JWT并返回claims
            Claims claims = parser.parseClaimsJws(jsonWebToken).getBody();
            log.info("token 负载信息{}", claims.toString());
            return claims.get("account").toString();
        } catch (Exception e) {
            e.printStackTrace();
            return StrUtil.EMPTY;
        }
    }
}
