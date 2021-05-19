package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.omg.CORBA.PRIVATE_MEMBER;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sun.print.PSPrinterJob;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("paramRule")
@RefreshScope
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;
    @Autowired
    private IRedisService redisService;

    /**
     * 自定义健康状态检查规则
     *
     * @param bParamRule 参数判读规则对象
     * @return CommonResponse  返回信息
     */
    @RequestMapping("/saveOrUpdateParamRule")
    public CommonResponse saveOrUpdateParamRule(@RequestBody BParamRule bParamRule) {
        //判断前端传来的paramId判断是否有对应的规则,不重复插入,无则插入新数据
        Long paramId = bParamRule.getParamId();
        BParamRule bParamRules = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).one();
        if (bParamRules != null) {
            return CommonResponse.error("该参数已配置规则,请勿重复添加");
        } else {
            paramRuleService.saveOrUpdate(bParamRule);
            //刷新参数判读规则Redis
            initParamRule();
        }
        return CommonResponse.success();

    }

    /**
     * 查询某个参数对应的判读规则
     *
     * @param paramId 参数ID
     * @return paramRuleList  返回参数对应的判读规则list
     */
    @RequestMapping("/queryRuleByParamId")
    public CommonResponse<List<BParamRule>> queryRuleByParamId(Long paramId) {
        List<BParamRule> paramRuleList = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        return CommonResponse.success(paramRuleList);
    }

    /**
     * 根据规则ID删除判读规则
     *
     * @param id 规则ID
     * @return
     */
    @RequestMapping("/removeParamRule")
    public CommonResponse removeParamRule(Long id) {
        paramRuleService.lambdaUpdate().eq(BParamRule::getId, id).remove();
        //刷新Redis缓存
        initParamRule();
        return CommonResponse.success("删除成功");
    }

    /**
     * 手动刷新判读规则缓存
     */
    @RequestMapping("/initParamRule")
    public CommonResponse initParamRule() {
        List<BParamRule> paramRuleList = paramRuleService.list();
        Map<Long, List<BParamRule>> paramIdRulesMap = paramRuleList.stream().collect(Collectors.groupingBy(BParamRule::getParamId));
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        paramIdRulesMap.forEach((key, value) -> {
            paramIdRulesJsonMap.put(String.valueOf(key), JacksonUtil.toJsonString(value));
        });
        try {
            redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paramIdRulesJsonMap);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return CommonResponse.success();
    }
}
