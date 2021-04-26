package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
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
@RequestMapping("paramRule")
@RefreshScope
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;

    /**
     * 自定义健康状态检查规则
     * @param bParamRule
     * @return
     */
    @RequestMapping("/saveOrUpdateParamRule")
    public CommonResponse saveOrUpdateParamRule(@RequestBody BParamRule bParamRule) {
        //判断前端传来的paramId判断是否有对应的规则,有则更新,无则插入新数据
        Long id = bParamRule.getId();
        BParamRule bParamRules = paramRuleService.lambdaQuery().eq(BParamRule::getId, id).one();
        if (bParamRules != null) {
            paramRuleService.saveOrUpdate(bParamRule);
            return CommonResponse.success();
        }
        return CommonResponse.error("");
    }

    /**
     * 查询参数对应的判读规则
     * @param bParamRule
     * @return
     */ @RequestMapping("/queryRuleByParamId")
    public CommonResponse<List<BParamRule>> queryRuleByParamId(@RequestBody BParamRule bParamRule) {
        Long paramId = bParamRule.getParamId();
        List<BParamRule> paramRuleList = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        return CommonResponse.success(paramRuleList);
    }
}
