package com.ht.cloud.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Slf4j
@Service
public class BParamRuleServiceImpl
      //  extends ServiceImpl<BParamRuleMapper, BParamRule> implements IBParamRuleService
{
//    @Autowired
//    IRedisService redisService;
//
//    @Autowired
//    IRUserMessageService messageService;
//
//    @Autowired
//    IBSatelliteService satelliteService;
//
//    @Autowired
//    private RocketMQService rocketMQService;
//
//    /**
//     * 参数健康状态判读
//     *
//     * @param isAssociated  是否被关联判读规则
//     * @param satelliteId   卫星id
//     * @param param         当前判读参数
//     * @param paramData     被当前参数当前值，用于设置errorFlag
//     * @param paramRuleList 当前参数被判读规则
//     */
//    @Override
//    public HealthCheckResult healthCheck(Boolean isAssociated, Long satelliteId
//            , BParam param, BParamData paramData, List<BParamRule> paramRuleList) {
//
//        HealthCheckResult healthCheckResult = new HealthCheckResult(paramData);
//        for (BParamRule paramRule : paramRuleList) {
//            RuleTypeEnum ruleType = RuleTypeEnum.getEnum(paramRule.getRuleType());
//            if (null == ruleType) {
//                pushRuleCfgErrorMsg(satelliteId, paramData.getTelemetryPlanId(), "判读规则配置判读类型出错", paramRule.getId());
//                continue;
//            }
//            HealthCheckDetail checkDetail = null;
//            switch (ruleType) {
//                case THRESHOLD:// 超出阈值1
//                    checkDetail = checkThreshold(param, paramData, paramRule);
//                    break;
//                case DESC_NORMAL:// 状态正确2
//                case DESC_ERROR:// 状态不正确3
//                    checkDetail = checkStatus(param, paramData, paramRule);
//                    break;
//                case NO_CHANGE_OVER_TIME: // 随时间无变化4
//                case DECREASE_WITH_TIME:// 随时间递减5
//                case INCREASE_WITH_TIME:// 随时间递增6
//                    checkDetail = checkChange(param, paramData, paramRule);
//                    break;
//                case COMBINE_CHECK:// 联合计算7
//                    checkDetail = checkCombineAlgorithm(param, paramData, paramRule);
//                    break;
//                case RANGE_CHANGE:// 范围变化9:
//                    checkDetail = checkRangeChange(param, paramData, paramRule);
//                default:
//            }
//            /*主规则异常，有被关联规则不报警 */
//            if (StrUtil.isNotBlank(paramRule.getAssociateRuleId())) {
//                /* 若主规则判断正常，则进行关联判断 */
//                if (ObjectUtil.isEmpty(checkDetail)) {
//                    /* 被关联规则异常，第一个不满足条件的规则报警 */
//                    HealthCheckResult assCheckResult = combineCheck(paramData, paramRule.getAssociateRuleId());
//                    if (CollectionUtil.isNotEmpty(assCheckResult.getCheckDtlList())) {
//                        healthCheckResult.getCheckDtlList().addAll(assCheckResult.getCheckDtlList());
//                    }
//                }
//            } else {
//                healthCheckResult.addCheckDetail(checkDetail);
//            }
//        }
//        return healthCheckResult;
//    }
//
//
//    /**
//     * 推送判读规则错误信息到钉钉
//     */
//    private void pushRuleCfgErrorMsg(Long satelliteId, Long telemetryPlanId, String title, Long ruleId) {
//        String keyFmt = "%s#%s";
//        String redisKey = String.format(keyFmt, title, ruleId);
//        Object historyValue = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, redisKey);
//        if (null == historyValue || !Long.valueOf(historyValue.toString()).equals(telemetryPlanId)) {
//            DingTalkMessage msg = new DingTalkMessage(satelliteId, title, ruleId + " # 配置异常", DingTalkLogEnum.PARAM_ERROR.getValue());
//            msg.setLevel(1);
//            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
//            redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_HISTORY_ERROR, redisKey, telemetryPlanId, 3600);
//        }
//    }
//
//    /**
//     * 关联判断，满足前置条件时，才报警
//     *
//     * @param currData
//     * @param associatedRuleId
//     * @return
//     */
//    private HealthCheckResult combineCheck(BParamData currData, String associatedRuleId) {
//        HealthCheckResult checkResult = new HealthCheckResult(null);
//        String[] paramRuleIds = associatedRuleId.split(",");
//        Long telemetryPlanId = currData.getTelemetryPlanId(), satelliteId = currData.getSatelliteId();
//        for (String ruleId : paramRuleIds) {
//            Object ruleObj = ServiceUtil.util.getParamRuleEtyCache().get(ruleId);
//            if (null == ruleObj) {
//                pushRuleCfgErrorMsg(satelliteId, telemetryPlanId, "参数规则配置不全", Long.valueOf(ruleId));
//                log.error("参数规则配置不全，请检查{}", ruleId);
//                checkResult.addCheckDetail(new HealthCheckDetail());
//                break;
//            }
//            BParamRule paramRule = JacksonUtil.parseObject(ruleObj.toString(), BParamRule.class);
//            if (null == paramRule) {
//                pushRuleCfgErrorMsg(satelliteId, telemetryPlanId, "参数规则解析错误", Long.valueOf(ruleId));
//                log.error("参数规则解析错误，请检查{}, JSON STR=>{}", ruleId, ruleObj);
//                checkResult.addCheckDetail(new HealthCheckDetail());
//                break;
//            }
//            // 获取对应的参数信息
//            BParam ruleParam = JacksonUtil.parseObject(redisService
//                    .hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramRule.getParamId().toString())
//                    .toString(), BParam.class);
//            //拿当前帧的遥测参数
//            Object curParamDataObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, ruleParam.getId().toString());
//            if (ObjectUtil.isEmpty(curParamDataObj)) {
//                log.error("参数获取失败{}", ruleParam.getId());
//                checkResult.addCheckDetail(new HealthCheckDetail());
//                break;
//            }
//            BParamData bParamData = JacksonUtil.parseObject(curParamDataObj.toString(), BParamData.class);
//            if (bParamData == null) {
//                log.error("参数获取失败{}", ruleParam.getId());
//                checkResult.addCheckDetail(new HealthCheckDetail());
//                break;
//            }
//            /*星时误差超过70,直接判断为校验失败*/
//            long invSecond = Math.abs(LocalDateTimeUtil.between(bParamData.getSatelliteTime(), currData.getSatelliteTime()).getSeconds());
//            if (invSecond > 70) {
//                String errorMsgFmt = "%s 关联判读星时误差超过70S [%s~%s] => %s";
//                log.info("{}", String.format(errorMsgFmt, ruleParam.getParaCode(), LocalDateTimeUtil.formatNormal(bParamData.getSatelliteTime()), LocalDateTimeUtil.formatNormal(currData.getSatelliteTime()), invSecond));
//                checkResult.addCheckDetail(new HealthCheckDetail(bParamData));
//                break;
//            }
//            //递归判断
//            HealthCheckResult checkRet = healthCheck(true, satelliteId, ruleParam, bParamData, Arrays.asList(paramRule));
//            if (CollectionUtil.isNotEmpty(checkRet.getCheckDtlList())) {
//                checkResult.getCheckDtlList().addAll(checkRet.getCheckDtlList());
//                break;
//            }
//        }
//        return checkResult;
//    }
//
//    /**
//     * 类型为1 判断阈值 判断其是否超出范围
//     *
//     * @param param     参数
//     * @param paramData 参数数据
//     * @param paramRule 判读规则
//     */
//    private HealthCheckDetail checkThreshold(BParam param, BParamData paramData, BParamRule paramRule) {
//        String[] split = paramRule.getRuleDesc().split(",");
//        boolean isValid = ParamValidateUtil.validateThreshold(paramData.getParamValue().toString(), split[0], split[1]);
//        if (!isValid) {
//            String errorMsg = MarkdownUtil.boldContent(String.format("%s(%s)超出门限:", param.getParaName(), param.getParaCode())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("源码值：%s", paramData.getRawValue()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("工程值：%s", paramData.getParamValueDetail()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("阈值范围：(%s,%s)", split[0], split[1]);
//            return new HealthCheckDetail(paramData, RuleTypeEnum.THRESHOLD, errorMsg, paramRule);
//        }
//        return null;
//    }
//
//    /**
//     * paramRule类型为2或3 判断源码值是否含有状态类错误
//     *
//     * @param param     参数信息
//     * @param paramData 数据
//     * @param paramRule 规则
//     */
//    private HealthCheckDetail checkStatus(BParam param, BParamData paramData, BParamRule paramRule) {
//        String errorMsg;
//        Double paramValue = paramData.getParamValue();
//        Integer ruleType = paramRule.getRuleType();
//        String[] split = paramRule.getRuleDesc().split(",");
//        boolean isValid;
//        if (RuleTypeEnum.DESC_NORMAL.getType().equals(ruleType)) {
//            isValid = ParamValidateUtil.validateNormalStatus(paramValue.intValue(), split);
//            if (isValid) {
//                return null;
//            }
//            errorMsg = MarkdownUtil.boldContent(String.format("%s(%s)状态异常:工程值不为正常值", param.getParaName(), param.getParaCode())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("源码值：%s", paramData.getRawValue()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("正常值：%s", paramRule.getRuleDesc()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("工程值：%s", paramData.getParamValueDetail());
//            return new HealthCheckDetail(paramData, RuleTypeEnum.DESC_NORMAL, errorMsg, paramRule);
//        } else {
//            isValid = ParamValidateUtil.validateAbnormalStatus(paramValue.intValue(), split);
//            if (isValid) {
//                return null;
//            }
//            errorMsg = MarkdownUtil.boldContent(String.format("%s(%s)状态异常:工程值为异常值", param.getParaName(), param.getParaCode())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("源码值：%s", paramData.getRawValue()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("异常值：%s", paramRule.getRuleDesc()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("工程值：%s", paramData.getParamValueDetail());
//        }
//        return new HealthCheckDetail(paramData, RuleTypeEnum.DESC_ERROR, errorMsg, paramRule);
//    }
//
//    /**
//     * paramRule类型为4/5/6 判断源码值是否含有随时间变化类错误
//     *
//     * @param param     参数信息
//     * @param paramData 数据
//     * @param paramRule 规则
//     */
//    private HealthCheckDetail checkChange(BParam param, BParamData paramData, BParamRule paramRule) {
//        Long telemetryPlanId = paramData.getTelemetryPlanId();
//        BParamData preParamData = getHistoryData(telemetryPlanId, param);
//        if (ObjectUtil.isNull(preParamData)) {
//            return null;
//        }
//        Double preValue = preParamData.getParamValue();
//        Double currentValue = paramData.getParamValue();
//        /* 防止数值显示为科学记数法 */
//        String preValueDisplay = new BigDecimal(preValue).setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点
//        if (preValueDisplay.endsWith(".0000")) {// 若值无小数，则去掉.0
//            preValueDisplay = preValueDisplay.substring(0, preValueDisplay.length() - 5);
//        }
//        String currentValueDisplay = new BigDecimal(currentValue).setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点
//        if (currentValueDisplay.endsWith(".0000")) {// 若值无小数，则去掉.0
//            currentValueDisplay = currentValueDisplay.substring(0, currentValueDisplay.length() - 5);
//        }
//
//        /* 判断 */
//        String msg = MarkdownUtil.boldContent(String.format("%s(%s)随时间变化错误:", param.getParaName(), param.getParaCode())) +
//                MarkdownUtil.LINE_BREAK +
//                String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime())) +
//                MarkdownUtil.LINE_BREAK +
//                String.format("源码值：%s", paramData.getRawValue()) +
//                MarkdownUtil.LINE_BREAK +
//                String.format("上次工程值：%s", preValueDisplay) +
//                MarkdownUtil.LINE_BREAK +
//                String.format("工程值：%s", paramData.getParamValueDetail()) +
//                MarkdownUtil.LINE_BREAK +
//                String.format("变化：%s->%s", preValueDisplay, currentValueDisplay) +
//                MarkdownUtil.LINE_BREAK
//                + "正常随时间变化：";
//        Boolean isValid;
//
//        RuleTypeEnum ruleEnum = RuleTypeEnum.getEnum(paramRule.getRuleType());
//        switch (ruleEnum) {
//            case NO_CHANGE_OVER_TIME:
//                isValid = ParamValidateUtil.validateUnchanged(preValue, currentValue);
//                if (isValid) {
//                    return null;
//                }
//                return new HealthCheckDetail(paramData, RuleTypeEnum.NO_CHANGE_OVER_TIME, msg + "随时间不变", paramRule);
//            case DECREASE_WITH_TIME:
//                isValid = ParamValidateUtil.validateDecrease(param.getParaMask(), preValue, currentValue);
//                if (isValid) {
//                    return null;
//                }
//                return new HealthCheckDetail(paramData, RuleTypeEnum.DECREASE_WITH_TIME, msg + "随时间减小", paramRule);
//            case INCREASE_WITH_TIME:
//                isValid = ParamValidateUtil.validateIncrease(param.getParaMask(), preValue, currentValue);
//                if (isValid) {
//                    return null;
//                }
//                return new HealthCheckDetail(paramData, RuleTypeEnum.INCREASE_WITH_TIME, msg + "随时间增大", paramRule);
//            default:
//        }
//        return null;
//    }
//
//    /**
//     * 使用用户规定的计算规则对参数进行计算
//     *
//     * @param param     参数信息
//     * @param paramData 数据
//     * @param paramRule 规则
//     */
//    private HealthCheckDetail checkCombineAlgorithm(BParam param, BParamData paramData, BParamRule paramRule) {
//        Long telemetryPlanId = paramData.getTelemetryPlanId();
//        // 获得value
//        Double targetValue = paramData.getParamValue();
//        // 获取计算式内容
//        String algorithm = paramRule.getRuleDesc();
//        // 获取error_range
//        Double range = Double.parseDouble(paramRule.getErrorRange());
//        // 取出算式中包含的参数代号
//        String[] paramIdArr = RegexUtil.getNumAndLetter(algorithm);
//        /* 获取参数对应的value,并替换掉算式中对应的参数code */
//        for (String paramId : paramIdArr) {
//            BParamData bParamData = getHistoryData(telemetryPlanId, param);
//            if (bParamData == null) {
//                return null;
//            }
//            algorithm = algorithm.replace(paramId, bParamData.getParamValue().toString());
//        }
//
//        boolean isValid = ParamValidateUtil.validateAlgorithmicCalculation(targetValue, algorithm, range);
//        if (!isValid) {
//            String msg = MarkdownUtil.boldContent(String.format("%s(%s)计算异常:", param.getParaName(), param.getParaCode())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("源码值：%s", paramData.getRawValue()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("工程值：%s", paramData.getParamValueDetail()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("计算公式：%s", algorithm) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("允许最小偏差范围：%s", range);
//            return new HealthCheckDetail(paramData, RuleTypeEnum.COMBINE_CHECK, msg, paramRule);
//        }
//        return null;
//    }
//
//    /**
//     * 使用用户规定的计算规则对参数进行计算
//     *
//     * @param param     参数信息
//     * @param paramData 数据
//     * @param paramRule 规则
//     */
//    private HealthCheckDetail checkRangeChange(BParam param, BParamData paramData, BParamRule paramRule) {
//        HealthCheckDetail checkResult = null;
//        String paramId = param.getId().toString();
//        Long telemetryPlanId = paramData.getTelemetryPlanId();
//
//        BParamData preParamData = this.getHistoryDataForRangeCheck(telemetryPlanId, param);
//        if (ObjectUtil.isNull(preParamData)) {
//            /* 若之前无数据，将当前数据记录到Redis */
//            redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK, paramId, JacksonUtil.toJsonString(paramData));
//            log.info("无上一圈数据，直接返回,并当当前数据记录到paramRule");
//            return checkResult;
//        }
//
//        /* 校验规则 */
//        Double preValue = preParamData.getParamValue();
//        Double currentValue = paramData.getParamValue();
//        String ruleDesc = paramRule.getRuleDesc();
//        String[] rangeArr = StrUtil.deleteWhitespace(ruleDesc).split(",");
//        Boolean isValid = ParamValidateUtil.validateRangeChange(preValue, currentValue, Double.parseDouble(rangeArr[0]), Double.parseDouble(rangeArr[1]), param.getParaMask());
//
//        /* 防止数值显示为科学记数法 */
//        String preValueDisplay = new BigDecimal(preValue).setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点
//        if (preValueDisplay.endsWith(".0000")) {// 若值无小数，则去掉.0
//            preValueDisplay = preValueDisplay.substring(0, preValueDisplay.length() - 5);
//        }
//        String currentValueDisplay = new BigDecimal(currentValue).setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点
//        if (currentValueDisplay.endsWith(".0000")) {// 若值无小数，则去掉.0
//            currentValueDisplay = currentValueDisplay.substring(0, currentValueDisplay.length() - 5);
//        }
//
//        if (!isValid) {
//            /* 状态异常 */
//            String msg = MarkdownUtil.boldContent(String.format("%s(%s)变化异常:", param.getParaName(), param.getParaCode())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("星上时间：%s", DateUtil.formatByDefault(paramData.getSatelliteTime())) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("源码值：%s", paramData.getRawValue()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("上次工程值：%s", preValueDisplay) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("工程值：%s", paramData.getParamValueDetail()) +
//                    MarkdownUtil.LINE_BREAK +
//                    String.format("变化：%s->%s", preValueDisplay, currentValueDisplay);
//            checkResult = new HealthCheckDetail(paramData, RuleTypeEnum.COMBINE_CHECK, msg, paramRule);
//            // log.info("从{}[圈次{}]->{}[圈次{}]，状态异常", preValueDisplay, preParamData.getTelemetryPlanId(), currentValueDisplay, paramData.getTelemetryPlanId());
//        } else {
//            // log.info("从{}[圈次{}]->{}[圈次{}]，状态正常", preValueDisplay, preParamData.getTelemetryPlanId(), currentValueDisplay, paramData.getTelemetryPlanId());
//        }
//
//        /* 若判读结果显示异常，记录当前数据并直接判读结果 */
//        if (ObjectUtil.isNotNull(checkResult)) {
//            redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK, paramId, JacksonUtil.toJsonString(paramData));
//            // log.info("更新当前值{}[圈次{}]到rangeCheck", currentValue, paramData.getTelemetryPlanId());
//        }
//
//        return checkResult;
//    }
//
//    /**
//     * 获取参数历史数据
//     */
//    private BParamData getHistoryData(Long telemetryPlanId, BParam param) {
//        String paramId = param.getId().toString();
//        Object preParamDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_PRE, paramId);
//
//        if (ObjectUtil.isNull(preParamDataJson)) {
//            return null;
//        }
//
//        BParamData preParamData = JacksonUtil.parseObject(preParamDataJson.toString(), BParamData.class);
//        if (ObjectUtil.isNull(preParamData)) {
//            return null;
//        }
//
//        /*不需要与上一圈进行比较，历史圈次和当前圈次不一致，直接返回空*/
//        if (!param.getIsCompareWithPrevious() && !preParamData.getTelemetryPlanId().equals(telemetryPlanId)) {
//            return null;
//        }
//        return preParamData;
//    }
//
//    /**
//     * 获取参数历史数据（范围变化判读用）
//     */
//    private BParamData getHistoryDataForRangeCheck(Long telemetryPlanId, BParam param) {
//        BParamData preParamData;
//        String paramId = param.getId().toString();
//        Object preParamDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK, paramId);
//
//        if (ObjectUtil.isNull(preParamDataJson)) {
//            return null;
//        }
//
//        preParamData = JacksonUtil.parseObject(preParamDataJson.toString(), BParamData.class);
//        if (ObjectUtil.isNull(preParamData)) {
//            return null;
//        }
//
//        if (!preParamData.getTelemetryPlanId().equals(telemetryPlanId)) {
//            /* 历史圈次和当前圈次不一致 */
//            if (!param.getIsCompareWithPrevious()) {
//                /* 不需要与上一圈进行比较，直接返回空 */
//                return null;
//            }
//            /* 圈次不一致，获取上一圈的数据返回 */
//            preParamData = this.getHistoryData(telemetryPlanId, param);
//            /* 将上一圈最后一条数据作为本圈首条数据 */
//            if (ObjectUtil.isNotNull(preParamData)) {
//                preParamData.setTelemetryPlanId(telemetryPlanId);
//                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_RANGECHECK, paramId, JacksonUtil.toJsonString(preParamData));
//            }
//        }
//        // log.info("rangCheckRedis->{}[圈次{}]", preParamData.getParamValue(), preParamData.getTelemetryPlanId());
//        return preParamData;
//    }
}