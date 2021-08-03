package com.ht.cloud.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.RuleTypeEnum;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRUserMessageService;
import com.ht.cloud.service.IRUserParamService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ParamValidateUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.HealthCheckDetail;
import com.ht.cloud.vo.HealthCheckResult;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Service
@Slf4j
@Async
public class BParamRuleServiceImpl extends ServiceImpl<BParamRuleMapper, BParamRule> implements IBParamRuleService {
    @Autowired
    IRedisService redisService;

    @Autowired
    IRUserParamService userParamService;

    @Autowired
    IRUserSubscribeService userSubscribeService;

    @Autowired
    IRUserMessageService messageService;

    @Autowired
    BParamRuleMapper paramRuleMapper;

    @Autowired
    IBSatelliteService satelliteService;

    @Autowired
    private RocketMQService rocketMQService;

    /**
     * 参数健康状态判读
     *
     * @param satellite
     * @param
     */
    @Override
    public HealthCheckResult healthCheck(Boolean isAssociated, BSatellite satellite, BParam param, BParamData paramData,
                                         List<BParamRule> paramRuleList) {
        HealthCheckResult healthCheckResult = new HealthCheckResult(paramData);
        for (BParamRule paramRule : paramRuleList) {
            /* 若参数只用于关联判断，在非关联计算中，应该直接跳过*/
            if (!isAssociated && paramRule.getIsAssociated()) {
                continue;
            }
            /* 若常规判断正常，则进行关联判断 */
            boolean hasAssociatedRule = StrUtil.isNotBlank(paramRule.getAssociateRuleId());
            if (hasAssociatedRule) {
                if (!combineCheck(paramData, param, satellite, paramRule.getAssociateRuleId())) {
                    continue;
                }
            }
            RuleTypeEnum ruleType = RuleTypeEnum.getEnum(paramRule.getRuleType());
            if (null == ruleType) {
                pushRuleCfgErrorMsg(satellite.getId(), paramData.getTelemetryPlanId(), "判读规则配置判读类型出错", paramRule.getId());
                continue;
            }
            switch (ruleType) {
                case THRESHOLD:// 超出阈值1
                    healthCheckResult.addCheckDetail(isParaValueOutOfRange(param, paramData, paramRule));
                    break;
                case DESC_NORMAL:// 状态正确2
                case DESC_ERROR:// 状态不正确3
                    healthCheckResult.addCheckDetail(isParaValueInErrorStatus(param, paramData, paramRule));
                    break;
                case NO_CHANGE_OVER_TIME: // 随时间无变化4
                case DECREASE_WITH_TIME:// 随时间递减5
                case INCREASE_WITH_TIME:// 随时间递增6
                    healthCheckResult.addCheckDetail(isParaValueInErrorChange(param, paramData, paramRule));
                    break;
                case COMBINE_CHECK:// 联合计算7
                    healthCheckResult.addCheckDetail(doMath(param, paramData, paramRule));
                    break;
                default:
            }
        }
        return healthCheckResult;
    }

    /**
     * 推送判读规则错误信息到钉钉
     */
    private void pushRuleCfgErrorMsg(Long satelliteId, Long telemetryPlanId, String title, Long ruleId) {
        String keyFmt = "%s#%s";
        String redisKey = String.format(keyFmt, title, ruleId);
        Object historyValue = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, redisKey);
        if (null == historyValue || !Long.valueOf(historyValue.toString()).equals(telemetryPlanId)) {
            DingTalkMessage msg = new DingTalkMessage(satelliteId, title, ruleId + " # 配置异常", DingTalkLogEnum.PARAM_ERROR.getValue());
            msg.setLevel(1);
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, msg);
            redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, redisKey, telemetryPlanId, 3600);
        }
    }

    /**
     * 获取参数历史数据
     */
    private BParamData getHistoryParamData(BParamData currData, BParam param) {
        Object preParamData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID,
                currData.getParamId().toString());
        if (preParamData == null) {
            return null;
        }
        BParamData historyParamData = JacksonUtil.parseObject(preParamData.toString(), BParamData.class);
        if (historyParamData == null) {
            return null;
        }
        /*不需要与上一圈进行比较，历史圈次和当前圈次不一致，直接返回空*/
        if (!param.getIsCompareWithPrevious() && !historyParamData.getTelemetryPlanId().equals(currData.getTelemetryPlanId())) {
            return null;
        }
        return historyParamData;
    }

    /**
     * 关联判断，满足前置条件时，才报警
     */
    private Boolean combineCheck(BParamData currData, BParam param, BSatellite satellite, String associatedRuleId) {
        HealthCheckResult combineCheckResult = new HealthCheckResult(null);
        String[] paramRuleIds = associatedRuleId.split(",");
        for (String ruleId : paramRuleIds) {
            Object ruleObj = ServiceUtil.util.getParamRuleEtyCache().get(ruleId);
            if (null == ruleObj) {
                pushRuleCfgErrorMsg(satellite.getId(), currData.getTelemetryPlanId(), "参数规则配置不全", Long.valueOf(ruleId));
                log.error("参数规则配置不全，请检查{}", ruleId);
                return false;
            }
            BParamRule paramRule = JacksonUtil.parseObject(ruleObj.toString(), BParamRule.class);
            if (null == paramRule) {
                pushRuleCfgErrorMsg(satellite.getId(), currData.getTelemetryPlanId(), "参数规则解析错误", Long.valueOf(ruleId));
                log.error("参数规则解析错误，请检查{}, JSON STR=>", ruleId, ruleObj.toString());
                return false;
            }
            BParamData bParamData = getHistoryParamData(currData, param);
            if (bParamData == null) {
                combineCheckResult.addCheckDetail(new HealthCheckDetail());
                continue;
            }
            // 获取对应的参数信息
            BParam bParam = JacksonUtil.parseObject(redisService
                    .hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramRule.getParamId().toString())
                    .toString(), BParam.class);
            List<BParamRule> paramRuleList = new ArrayList<>();
            paramRuleList.add(paramRule);
            HealthCheckResult checkRet = healthCheck(true, satellite, bParam, bParamData, paramRuleList);
            if (CollectionUtil.isNotEmpty(checkRet.getCheckDtlList())) {
                return false;
            }
        }
        return combineCheckResult.getCheckDtlList().isEmpty();
    }

    /**
     * 类型为1 判断阈值 判断其是否超出范围
     *
     * @param bParam
     * @param paramData
     * @param paramRule
     * @return
     */
    private HealthCheckDetail isParaValueOutOfRange(BParam bParam, BParamData paramData, BParamRule paramRule) {
        String[] split = paramRule.getRuleDesc().split(",");
        boolean isValid = ParamValidateUtil.validateThreshold(paramData.getParamValue().toString(), split[0], split[1]);
        if (!isValid) {
            String errorMsg =
                    MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")超出门限:") + "\n\n"
                            + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n" + "源码值："
                            + paramData.getRawValue() + "\n\n" + "工程值：" + paramData.getParamValueDetail() + "\n\n" + "阈值范围：("
                            + split[0] + "," + split[1] + ")";
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), errorMsg);
            return new HealthCheckDetail(paramData, RuleTypeEnum.THRESHOLD, errorMsg, paramRule);
        }
        return null;
    }

    /**
     * paramRule类型为2或3 判断源码值是否含有状态类错误
     *
     * @param bParam    参数信息
     * @param paramData 数据
     * @param paramRule 规则
     * @return
     */
    private HealthCheckDetail isParaValueInErrorStatus(BParam bParam, BParamData paramData, BParamRule paramRule) {
        String errorMsg = "";
        Double paramValue = paramData.getParamValue();
        Integer ruleType = paramRule.getRuleType();
        String[] split = paramRule.getRuleDesc().split(",");
        boolean isValid;
        if (RuleTypeEnum.DESC_NORMAL.getType().equals(ruleType)) {
            isValid = ParamValidateUtil.validateNormalStatus(paramValue.intValue(), split);
            if (isValid) {
                return null;
            }
            errorMsg =
                    MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")状态异常:工程值不为正常值")
                            + "\n\n" + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n" + "源码值："
                            + paramData.getRawValue() + "\n\n" + "正常值:" + paramRule.getRuleDesc() + "\n\n" + "工程值："
                            + paramData.getParamValueDetail();
            return new HealthCheckDetail(paramData, RuleTypeEnum.DESC_NORMAL, errorMsg, paramRule);
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), errorMsg);
        } else {
            isValid = ParamValidateUtil.validateAbnormalStatus(paramValue.intValue(), split);
            if (isValid) {
                return null;
            }
            errorMsg =
                    MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")状态异常:工程值为异常值")
                            + "\n\n" + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n" + "源码值："
                            + paramData.getRawValue() + "\n\n" + "异常值:" + paramRule.getRuleDesc() + "\n\n" + "工程值："
                            + paramData.getParamValueDetail();
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), errorMsg);
        }
        return new HealthCheckDetail(paramData, RuleTypeEnum.DESC_ERROR, errorMsg, paramRule);
    }

    /**
     * paramRule类型为4/5/6 判断源码值是否含有随时间变化类错误
     *
     * @param bParam    参数信息
     * @param paramData 数据
     * @param paramRule 规则
     * @return 判读消息
     */
    private HealthCheckDetail isParaValueInErrorChange(BParam bParam, BParamData paramData, BParamRule paramRule) {
        BParamData bParamData = getHistoryParamData(paramData, bParam);
        if (null == bParamData) {
            return null;
        }
        Double preValue = bParamData.getParamValue();
        Double currentValue = paramData.getParamValue();
        /* 防止数值显示为科学记数法 */
        String preValueDisplay = new BigDecimal(preValue).setScale(4, BigDecimal.ROUND_HALF_DOWN).toString(); // 保留到4位小数点
        if (preValueDisplay.endsWith(".0000")) {// 若值无小数，则去掉.0
            preValueDisplay = preValueDisplay.substring(0, preValueDisplay.length() - 5);
        }
        String currentValueDisplay = new BigDecimal(currentValue).setScale(4, BigDecimal.ROUND_HALF_DOWN).toString(); // 保留到4位小数点
        if (currentValueDisplay.endsWith(".0000")) {// 若值无小数，则去掉.0
            currentValueDisplay = currentValueDisplay.substring(0, currentValueDisplay.length() - 5);
        }

        /* 判断 */
        String msg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")随时间变化错误:")
                + "\n\n" + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n" + "源码值："
                + paramData.getRawValue() + "\n\n" + "上次工程值：" + preValueDisplay + "\n\n" + "工程值："
                + paramData.getParamValueDetail() + "\n\n" + "变化：" + preValueDisplay + "->" + currentValueDisplay + "\n\n"
                + "正常随时间变化：";
        Boolean isValid;

        RuleTypeEnum ruleEnum = RuleTypeEnum.getEnum(paramRule.getRuleType());
        switch (ruleEnum) {
            case NO_CHANGE_OVER_TIME:
                isValid = ParamValidateUtil.validateUnchanged(preValue, currentValue);
                if (isValid) {
                    return null;
                }
                // log.info("error :参数id:{}, 异常类型{}, message:{}", paramId, paramRule.getRuleType(), msg + "保持不变");
                return new HealthCheckDetail(paramData, RuleTypeEnum.NO_CHANGE_OVER_TIME, msg + "随时间不变", paramRule);
            case DECREASE_WITH_TIME:
                isValid = ParamValidateUtil.validateDecrease(bParam.getParaMask(), preValue, currentValue);
                if (isValid) {
                    return null;
                }
                // log.info("error :参数id:{}, 异常类型{}, message:{}", paramId, paramRule.getRuleType(), msg + "数值减小");
                return new HealthCheckDetail(paramData, RuleTypeEnum.DECREASE_WITH_TIME, msg + "随时间减小", paramRule);
            case INCREASE_WITH_TIME:
                isValid = ParamValidateUtil.validateIncrease(bParam.getParaMask(), preValue, currentValue);
                if (isValid) {
                    return null;
                }
                // log.info("error :参数id:{}, 异常类型{}, message:{}", paramId, paramRule.getRuleType(), msg + "数值增大");
                return new HealthCheckDetail(paramData, RuleTypeEnum.INCREASE_WITH_TIME, msg + "随时间增大", paramRule);
            default:
        }
        return null;
    }

    /**
     * 使用用户规定的计算规则对参数进行计算
     *
     * @param bParam    参数信息
     * @param paramData 数据
     * @param paramRule 规则
     * @return 判读消息
     */

    private HealthCheckDetail doMath(BParam bParam, BParamData paramData, BParamRule paramRule) {
        // 获得value
        Double targetValue = paramData.getParamValue();
        // 获取计算式内容
        String algorithm = paramRule.getRuleDesc();
        // 获取error_range
        Double range = Double.parseDouble(paramRule.getErrorRange());
        // 取出算式中包含的参数代号
        String[] paramIdArr = RegexUtil.getNumAndLetter(algorithm);
        /* 获取参数对应的value,并替换掉算式中对应的参数code */
        for (int i = 0, len = paramIdArr.length; i < len; i++) {
            BParamData bParamData = getHistoryParamData(paramData, bParam);
            if (bParamData == null) {
                return null;
            }
            algorithm = algorithm.replace(paramIdArr[i], bParamData.getParamValue().toString());
        }

        boolean Calculation = ParamValidateUtil.validateAlgorithmicCalculation(targetValue, algorithm, range);
        if (!Calculation) {
            String msg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")计算异常:")
                    + "\n\n" + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n" + "源码值："
                    + paramData.getRawValue() + "\n\n" + "工程值：" + paramData.getParamValueDetail() + "\n\n" + "计算公式："
                    + algorithm + "\n\n" + "允许最小偏差范围：" + range;
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), msg);
            return new HealthCheckDetail(paramData, RuleTypeEnum.COMBINE_CHECK, msg, paramRule);
        }
        return null;
    }
    
    public static void main(String[] args) {
        String algorithm= "(000001==1)&&(000002==1) || ((000003==3)||000004==2)";
        String[] paramIdArr = RegexUtil.getNumAndLetter(algorithm);
        System.out.println(JacksonUtil.toJsonString(paramIdArr));
        System.out.println("1401212338832408576".length());
    }
}