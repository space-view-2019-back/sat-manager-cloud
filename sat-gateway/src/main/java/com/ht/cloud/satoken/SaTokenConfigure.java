package com.ht.cloud.satoken;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.reactor.filter.SaReactorFilter;
import cn.dev33.satoken.router.SaHttpMethod;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.ht.cloud.bo.CommonResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @program: sat-manager-cloud
 * @description: Sa-Token配置类
 * @author: JiachengLai
 * @create: 2022-06-10
 **/
@Slf4j
@Configuration
public class SaTokenConfigure {
    /**
     * 注册Sa-Token全局过滤器
     */
    @Bean
    public SaReactorFilter getSaReactorFilter() {
        return new SaReactorFilter()
                // 拦截地址
                .addInclude("/**")
                // 前置函数：在每次认证函数之前执行
                .setBeforeAuth(obj -> {
                    // 允许跨域
                    this.permitCors();
                    // 允许预检
                    this.allowOptions();
                })
                // 鉴权方法：每次访问进入
                .setAuth(obj -> {
                    /* 放行公开接口 */
                    SaRouter.match("/sat-auth/user/login", "/sat-user/user/register")
                            .stop();

                    // 登录校验 -- 拦截所有路由
                    SaRouter.match("/**", r -> {
                        StpUtil.checkLogin();
                    });
                })
                // 异常处理方法：每次setAuth函数出现异常时进入
                .setError(e -> CommonResponse.error(SaResult.error(e.getMessage())))
                ;
    }

    /**
     * 允许跨域
     */
    private void permitCors() {
        // 设置跨域响应头
        SaHolder.getResponse()
                // 允许指定域访问跨域资源
                .setHeader("Access-Control-Allow-Origin", "*")
                // 允许所有请求方式
                .setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS, DELETE")
                // 有效时间
                .setHeader("Access-Control-Max-Age", "3600")
                // 允许的header参数
                .setHeader("Access-Control-Allow-Headers", "*");
    }

    /**
     * 允许预检
     */
    private void allowOptions() {
        // 如果是预检请求，则立即返回到前端
        SaRouter.match(SaHttpMethod.OPTIONS)
                .free(r -> {
                    // do nothing
                })
                .back();
    }
}
