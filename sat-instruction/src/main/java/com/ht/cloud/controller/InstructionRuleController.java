package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BInstructionRule;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.enums.InstructionStageTypeEnum;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.InstructionValidateService;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
@RestController
@RequestMapping("/insRule")
public class InstructionRuleController {

    @Autowired
    public IBInstructionRuleService instructionRuleService;

    @Autowired
    public InstructionValidateService instructionValidateService;

    @Autowired
    public IRedisService redisService;

    @Autowired
    public IBProviderService providerService;

    /**
     * 增加指令规则
     */
    public CommonResponse<String> saveOrUpdate(@RequestParam String condition) {
        BInstructionRule addIns = JacksonUtil.parseObject(condition, BInstructionRule.class);
        /* 表达式校验*/
        if (RuleTypeConstant.EXPRESSION_CALC == addIns.getRuleType()) {
            String ruleDesc = addIns.getRuleDesc();
            // 没有配置表达式
            if (StringUtils.isEmpty(ruleDesc)) {
                return CommonResponse.error("必须配置表达式");
            }
            String[] paramIdArr = RegexUtil.getNumAndLetter(ruleDesc);
            // 正常ID值替换
            for (int parIndex = 0; parIndex < paramIdArr.length; parIndex++) {
                String parId = paramIdArr[parIndex];
                // 双数为ID
                if (parIndex % 2 == 0) {
                    ruleDesc = ruleDesc.replace(parId, "0");
                }
            }
            Boolean result = ParamValidateUtil.validateBoolean(ruleDesc);
            if (null == result) {
                return CommonResponse.error("表达式配置错误");
            }
        }
        if (null == addIns.getId()) {
            addIns.setStatus(true);
        }
        Map<Long, Long> satMap = new HashMap<>();
        satMap.put(addIns.getSatelliteId(), addIns.getSatelliteId());
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
        String redisKey =
                String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTION_RULE_TYPE_ID, addIns.getSatelliteId(),
                        String.format(StringUtil.RULE_KEY_FMT, addIns.getStageType(), addIns.getInstructionType()),
                        addIns.getAssociatedInstructionId());
        /* 检查正确，移除对应的缓存信息 */
        redisService.del(redisKey);
        /* 数据更新 */
        instructionRuleService.saveOrUpdate(addIns);
        return CommonResponse.success();
    }


    /**
     * 修改指令规则状态
     */
    public CommonResponse<String> changeStatus(@RequestParam("ids") List<Long> ids,
                                               @RequestParam("isEnable") boolean isEnable) {
        List<BInstructionRule> insRulsList = instructionRuleService.lambdaQuery().in(BInstructionRule::getId, ids)
                .eq(BInstructionRule::getStatus, !isEnable).list();
        if (CollectionUtil.isEmpty(insRulsList)) {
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
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
        /* 检查正确，移除对应的缓存信息 */
        redisService.del(ruleMap.keySet().stream().collect(Collectors.toList()));
        /* 数据更新 */
        instructionRuleService.lambdaUpdate().in(BInstructionRule::getId, ids)
                .eq(BInstructionRule::getStatus, !isEnable).set(BInstructionRule::getStatus, isEnable).update();
        return CommonResponse.success();
    }

    @RequestMapping(value = "/lockSatelliteStatus")
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<String> lockSatelliteStatus(@RequestParam("satId") Long satId) {
        // 判断是否已经启动了线程
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_SATELLITE_UP_STATUS, satId);
        if (!redisService.hasKey(redisKey)) {
            log.info("启动上行状态判断线程 #{}", satId);
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                redisService.set(redisKey, Boolean.FALSE.toString());
                List<BInstructionRule> ruleList = instructionRuleService.getEntityByCache(InstructionStageTypeEnum.COMMON_BEFOR_JUDGE, satId, null, 3);
                if (CollectionUtil.isNotEmpty(ruleList)) {
                    BInstructionRule beforeRule = ruleList.get(0);
                    // 循环填充上行状态
                    while (redisService.hasKey(redisKey)) {
                        try {
                            String validateRet = instructionValidateService.validateEvalExpression(beforeRule);
                            redisService.set(redisKey, String.valueOf(StringUtil.isEmpty(validateRet)));
                        } catch (Exception e) {
                            redisService.set(redisKey, Boolean.FALSE.toString());
                            log.error("表达式计算错误", e);
                        }
                        ThreadUtil.safeSleep(1000);
                    }
                }
                log.info("上行状态判断线程 #{} 运行结束", satId);
            });
        }
        return CommonResponse.success();
    }

    /**
     * @param satMap
     * @return
     */
    private CommonResponse<String> validateSatelliteStatus(Map<Long, Long> satMap) {
        /*检查供应商下的卫星是否过境*/
        for (Long satId : satMap.keySet()) {
            String telemetryKey =
                    String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satId);
            Object objData = redisService.get(telemetryKey);
            if (null != objData) {
                Object satObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, satId.toString());
                if (null != satObj) {
                    BSatellite sat = JacksonUtil.parseObject(satObj.toString(), BSatellite.class);
                    return CommonResponse.error(sat.getCnName() + " 正在过境，请稍后修改");
                }
                return CommonResponse.error("卫星正在过境，请稍后修改");
            }
        }
        return CommonResponse.success();
    }

}