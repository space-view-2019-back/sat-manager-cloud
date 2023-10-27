package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.cache.RedisCacheInitializer;
import com.ht.cloud.model.bo.CommonResponse;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("paramRule")
@RefreshScope
public class ParamRuleController {
    @RequestMapping(value = "/resetCache")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Object> resetCache() {
        /* 刷新相关参数规则缓存 */
        RedisCacheInitializer.initParamIdParamJsonMap();
        CacheManager.buildIdParamRuleCache();
        CacheManager.buildParamIdRulesCache();
        return CommonResponse.success();
    }
}
