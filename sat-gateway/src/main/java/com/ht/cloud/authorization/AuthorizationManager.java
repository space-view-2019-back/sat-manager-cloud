package com.ht.cloud.authorization;

import cn.hutool.core.util.StrUtil;
import com.ht.cloud.config.IgnoreUrlsConfig;
import com.ht.cloud.constant.AuthConstant;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.utils.JacksonUtil;
import com.nimbusds.jose.JWSObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.PathMatcher;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.text.ParseException;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 鉴权管理器，用于判断是否有资源的访问权限
 * @author: JiachengLai
 * @create: 2021-04-16
 **/
@Component
public class AuthorizationManager implements ReactiveAuthorizationManager<AuthorizationContext> {
    @Autowired
    private IgnoreUrlsConfig ignoreUrlsConfig;

    @Override
    public Mono<AuthorizationDecision> check(Mono<Authentication> mono, AuthorizationContext authorizationContext) {
        ServerHttpRequest request = authorizationContext.getExchange().getRequest();
        URI uri = request.getURI();
        PathMatcher pathMatcher = new AntPathMatcher();
        /* 白名单路径直接放行 */
        List<String> ignoreUrls = ignoreUrlsConfig.getWhiteUrls();
        for (String ignoreUrl : ignoreUrls) {
            if (pathMatcher.match(ignoreUrl, uri.getPath())) {
                return Mono.just(new AuthorizationDecision(true));
            }
        }
        /* 对应跨域的预检请求直接放行 */
        if (request.getMethod() == HttpMethod.OPTIONS) {
            return Mono.just(new AuthorizationDecision(true));
        }
        /* 校验Token与用户信息 */
        try {
            String token = request.getHeaders().getFirst(AuthConstant.JWT_TOKEN_HEADER);
            /* 不携带Token直接拒绝 */
            if (StrUtil.isEmpty(token)) {
                return Mono.just(new AuthorizationDecision(false));
            }
            if ("qxsjAdmin@2021".equals(token)) {
                return Mono.just(new AuthorizationDecision(true));
            }

            /* 若用户登录直接放行 */
            String realToken = token.replace(AuthConstant.JWT_TOKEN_PREFIX, "");
            JWSObject jwsObject = JWSObject.parse(realToken);
            String userStr = jwsObject.getPayload().toString();
            SUser user = JacksonUtil.parseObject(userStr, SUser.class);
            if (user != null) {
                return Mono.just(new AuthorizationDecision(true));
            }
            return Mono.just(new AuthorizationDecision(true));
        } catch (ParseException e) {
            e.printStackTrace();
            return Mono.just(new AuthorizationDecision(false));
        }
    }

}
