package com.ht.cloud.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StringUtil;

import cn.hutool.core.collection.CollectionUtil;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@RestController
@RequestMapping("/insRule")
public class InstructionRuleController {

    @Autowired
    public IBInstructionRuleService instructionRuleService;
    
    @Autowired
    public IRedisService redisService;
    
    @Autowired
    public IBProviderService providerService;

    /**
     * 修改指令规则状态
     */
    @RequestMapping(value = "/changeStatus")
    public CommonResponse<Object> changeStatus(@RequestParam("ids") List<Long> ids,
        @RequestParam("isEnable") boolean isEnable) {
        List<BInstructionRule> insRulsList = instructionRuleService.lambdaQuery().in(BInstructionRule::getId, ids)
            .eq(BInstructionRule::getStatus, !isEnable).list();
        if(CollectionUtil.isEmpty(insRulsList)) {
            return CommonResponse.success();
        }
        Map<String, Long> ruleMap = new HashMap<>();
        Map<Long, Long> satMap = new HashMap<>();
        insRulsList.stream().forEach(item -> {
            String redisKey =
                String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID, item.getSatelliteId(),
                    String.format(StringUtil.RULE_KEY_FMT, item.getStageType(), item.getInstructionType()),
                    item.getAssociatedInstructionId());
            ruleMap.put(redisKey, item.getSatelliteId());
            satMap.put(item.getSatelliteId(), item.getSatelliteId());
        });
        List<BProvider> providerList =
            providerService.lambdaQuery().select(BProvider::getId).eq(BProvider::getIsDisable, false).list();
        /*检查供应商下的卫星是否过境*/
        if (CollectionUtil.isNotEmpty(providerList)) {
            for (BProvider bProvider : providerList) {
                for (Long satId : satMap.keySet()) {
                    String telemetryKey =
                        String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,
                            bProvider.getId(), satId);
                    Object objData = redisService.get(telemetryKey);
                    if (null != objData) {
                        Object satObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, satId.toString());
                        if(null != satObj) {
                            BSatellite sat = JacksonUtil.parseObject(satObj.toString(), BSatellite.class);
                            return CommonResponse.error(sat.getCnName()+" 正在过境，请稍后修改");
                        }
                        return CommonResponse.error("卫星正在过境，请稍后修改");
                    }
                }
            }
        }
        /* 检查正确，移除对应的缓存信息 */
        redisService.del(ruleMap.keySet().stream().collect(Collectors.toList()));
        /* 数据更新 */
        instructionRuleService.lambdaUpdate().in(BInstructionRule::getId, ids)
            .eq(BInstructionRule::getStatus, !isEnable).set(BInstructionRule::getStatus, isEnable).update();
        return CommonResponse.success();
    }

}