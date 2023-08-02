package com.ht.cloud.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.Charsets;

import java.util.Base64;

@Slf4j
public class AitUtil {

    private static String BASE64_SECURITY = Base64.getEncoder().encodeToString("SailMI".getBytes(Charsets.UTF_8));

    public static void main(String[] args) {
        String jwt = "eyJ0eXAiOiJKc29uV2ViVG9rZW4iLCJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJpc3N1c2VyIiwiYXVkIjoiYXVkaWVuY2UiLCJ0ZW5hbnRfaWQiOiIwMDAwMDAiLCJyb2xlX25hbWUiOiIiLCJ1c2VyX2NvZGUiOiI4MjU1MzI2NTk5NjU1NjUzMzc2IiwidXNlcl9pZCI6IiIsInRva2VuX3R5cGUiOiJhY2Nlc3NfdG9rZW4iLCJlbnRlcnByaXNlX2lkIjoiMDAwMDAwIiwiYWNjb3VudCI6InlpbnpoYW9odWkiLCJjbGllbnRfaWQiOiJBVFBXZWJDbGllbnRfREVTSyIsImV4cCI6MTY4ODM2NDM0NSwibmJmIjoxNjg4MDA0MzQ1fQ.N1-WNGWxV_ROtH4ptmNmRvVLqqEHKvzP8PzN1zoLV5k";
        // Get the claims from the JWS object
        parseJWT(jwt);
    }

    public static String parseJWT(String jsonWebToken) {
        try {
            Claims claims = Jwts.parser().setSigningKey(Base64.getDecoder().decode(BASE64_SECURITY)).parseClaimsJws(jsonWebToken).getBody();
            log.info("token 负载信息{}", claims.toString());
            return claims.get("account").toString();
        } catch (Exception var2) {
            var2.printStackTrace();
            return StrUtil.EMPTY;
        }
    }
}
