package com.ht.cloud.controller;

import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("check")
@RefreshScope
public class CheckController {
    @Autowired
    private IBParamRuleService paramRuleService;

    //自定义健康状态检查规则
    @RequestMapping("/setRules")
    public void setRules(@RequestBody BParamRule bParamRule) {
        //判断前端传来的paramId判断是否有对应的规则,有则更新,无则插入新数据
        Long paramId = bParamRule.getParamId();
        List<BParamRule> paramList = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        paramList.forEach(paramRule -> {
            paramRuleService.setRules(paramRule);
        });
    }
}
