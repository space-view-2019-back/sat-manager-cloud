package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.utils.ServiceUtil;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("paramRule")
@RefreshScope
public class ParamRuleController {
    @RequestMapping(value = "/resetCache")
    public CommonResponse<Object> resetCache() {
        /* 刷新相关参数规则缓存 */
        ServiceUtil.util.resetParamRuleEtyCache();
        ServiceUtil.util.resetParamRulesCache();
        return CommonResponse.success();
    }
}
