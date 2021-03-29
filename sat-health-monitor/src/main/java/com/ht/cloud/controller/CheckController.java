package com.ht.cloud.controller;

import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.script.ScriptException;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("check")
@RefreshScope
public class CheckController {
    @Autowired
    private IBParamRuleService ibParamRuleService;


    /*健康状态检查*/
    @RequestMapping("/healthCheck")
    public void thresholdCheck(@RequestBody BParamData bParamData) {
        /*先取出参数ID与数据库进行比对,看数据库中是否有该参数对应的规则,
         如果有则判断paramValue是否为空,为空则跳过,不为空则进行判读*/
        Long paraId = bParamData.getParamId();
        List<BParamRule> paramRuleList = ibParamRuleService.lambdaQuery()
                .eq(BParamRule::getParamId, paraId).list();
        System.out.println(paramRuleList);
        paramRuleList.forEach(paramRule -> {
            try {
                ibParamRuleService.healthCheck(bParamData, paramRule);
            } catch (ScriptException e) {
                log.error("", e);
            }
        });
    }

    //自定义健康状态检查规则
    @RequestMapping("/setRules")
    public void setRules(@RequestBody BParamRule bParamRule) {
        //判断前端传来的paramId判断是否有对应的规则,有则更新,无则插入新数据
        Long paramId = bParamRule.getParamId();
        List<BParamRule> paramList = ibParamRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        paramList.forEach(paramRule -> {
            ibParamRuleService.setRules(paramRule);
        });
    }
}
