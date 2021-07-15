package com.ht.cloud.service.impl;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.InstructionValidateService;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class InstructionValidateServiceImpl implements InstructionValidateService {

    @Autowired
    private IRedisService redisService;

    @Override
    public String validateParamInfo(BParamData paramData, BInstructionRule instructionRule) {
        Integer ruleType = instructionRule.getRuleType();
        if (RuleTypeConstant.EVAL_CALC != ruleType.intValue()
                && null == paramData) {
            return null;
        }
        String ruleDesc = instructionRule.getRuleDesc();
        switch (ruleType) {

            case RuleTypeConstant.THRESHOLD:// 判断阈值
                return validateThreshold(paramData.getParamValue(), ruleDesc);

            case RuleTypeConstant.DESC_NORMAL:// 判断正常值
                return validateNormalStatus(paramData.getParamValue(), ruleDesc);

            case RuleTypeConstant.DESC_ERROR:// 判断异常值
                return validateAbnormalStatus(paramData.getParamValue(), ruleDesc);

            case RuleTypeConstant.NO_CHANGE_OVER_TIME: // 判断随时间无变化
                return validateUnChanged(paramData);

            case RuleTypeConstant.DECREASE_WITH_TIME:// 判断随时间递减
                return validateDecrease(paramData);

            case RuleTypeConstant.INCREASE_WITH_TIME:// 判断随时间递增
                return validateIncrease(paramData);

            case RuleTypeConstant.MODULE_STACK: // 模加
                return validateModularAddition(paramData, ruleDesc);

            case RuleTypeConstant.EVAL_CALC: // 表达式计算
                return validateEvalExpression(instructionRule);

            default:
                break;
        }
        return null;
    }

    /**
     * 判断阈值
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateThreshold(Double paramValue, String ruleDesc) {
        String[] values = ruleDesc.split(",");
        if (ParamValidateUtil.validateThreshold(paramValue, Double.valueOf(values[0]),
                Double.valueOf(values[1]))) {
            return String.format(StringUtil.BRACKETS_FORMAT, ruleDesc);
        }
        log.error("判断阈值 出现错误。。。{}==>>{}", paramValue, ruleDesc);
        return null;
    }

    /**
     * 判断正常值
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateNormalStatus(Double paramValue, String ruleDesc) {
        if (ParamValidateUtil.validateNormalStatus(paramValue.longValue(), ruleDesc.split(","))) {
            return String.format(StringUtil.BRACKETS_FORMAT, ruleDesc);
        }
        log.error("判断正常值 出现错误。。。{}==>>{}", paramValue, ruleDesc);
        return null;
    }

    /**
     * 判断异常值
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateAbnormalStatus(Double paramValue, String ruleDesc) {
        if (ParamValidateUtil.validateAbnormalStatus(paramValue.longValue(), ruleDesc.split(","))) {
            return String.format(StringUtil.BRACKETS_FORMAT, ruleDesc);
        }
        log.error("判断异常值 出现错误。。。{}==>>{}", paramValue, ruleDesc);
        return null;
    }

    /**
     * 判断模加
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateModularAddition(BParamData paramData, String ruleDesc) {
        String[] split = ruleDesc.split(",");
        Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
        if (ParamValidateUtil.validateModularAddition(paramData.getParamValue().longValue(), newParaValue.longValue(), Long.valueOf(split[0]), Long.valueOf(split[2]))) {
            return StringUtil.ADD_STR + Long.valueOf(split[0]);
        }
        log.error("判断模加 出现错误。。。{} + {}==>>{} 【进制：{} 】", paramData.getParamValue().longValue(), Long.valueOf(split[0]), newParaValue.longValue(), Long.valueOf(split[2]));
        return null;
    }

    private String validateEvalExpression(BInstructionRule instructionRule) {
        String ruleDesc = instructionRule.getRuleDesc();
        //没有配置表达式
        if (StringUtils.isEmpty(ruleDesc)) {
            return null;
        }
        String[] paramIdArr = RegexUtil.getNumAndLetter(ruleDesc);
        List<Long> paramIdList = new ArrayList<>();
        //正常ID值替换
        for (int parIndex = 0; parIndex < paramIdArr.length; parIndex++) {
            String parId = paramIdArr[parIndex];
            // 双数为ID
            if (parIndex % 2 == 0) {
                Long paramId = Long.valueOf(parId);
                if (!paramIdList.contains(paramId)) {
                    paramIdList.add(paramId);
                }
                String val = "0";
                BParamData data = null;
                try {
                    data = getNewParamData(paramId);
                    val = data.getParamValue().toString();
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                }
                ruleDesc = ruleDesc.replace(parId, val);
            }
        }
        instructionRule.setParamIdList(paramIdList);
        Boolean result = ParamValidateUtil.executeJsScript(ruleDesc, Boolean.class);
        /*与预期结果一致*/
        if (instructionRule.getExpectResult().equals(result)) {
            return "success";
        }
        log.info("表达式计算错误，原表达式：{},转换后：{}", instructionRule.getRuleDesc(), ruleDesc);
        return null;
    }

    /**
     * 判断随时间不变
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateUnChanged(BParamData paramData) {
        Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
        if (ParamValidateUtil.validateUnchanged(paramData.getParamValue(), newParaValue)) {
            return String.format(StringUtil.BRACKETS_FORMAT, newParaValue);
        }
        log.error("判断随时间不变 出现错误。。。{}==>>{}", paramData.getParamValue(), newParaValue);
        return null;
    }

    /**
     * 判断随时间递增
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateIncrease(BParamData paramData) {
        Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
        if (ParamValidateUtil.validateIncrease(paramData.getParamValue(), newParaValue)) {
            return String.format(StringUtil.BRACKETS_FORMAT, paramData.getParamValue(), newParaValue);
        }
        log.error("判断随时间递增 出现错误。。。{}==>>{}", paramData.getParamValue(), newParaValue);
        return null;
    }

    /**
     * 判断随时间递减
     *
     * @param paramValue 源码值
     * @param ruleDesc   待解析的规则描述
     * @return 校验正确，返回描述，校验失败 返回null
     */
    private String validateDecrease(BParamData paramData) {
        Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
        if (ParamValidateUtil.validateDecrease(paramData.getParamValue(), newParaValue)) {
            return String.format(StringUtil.BRACKETS_FORMAT, paramData.getParamValue(), newParaValue);
        }
        log.error("判断随时间递减 出现错误。。。{}==>>{}", paramData.getParamValue(), newParaValue);
        return null;
    }

    /**
     * 获取缓存最新的paramData
     *
     * @param paramData
     * @return
     */
    @Override
    public BParamData getNewParamData(Long paramId) {
        if (null != paramId) {
            // 获取最新值
            Object dbData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(paramId));
            if (ObjectUtils.isEmpty(dbData)) {
                throw new RuntimeException("获取历史值错误 ==> " + paramId);
            }
            return JacksonUtil.parseObject(dbData.toString(), BParamData.class);
        }
        return null;
    }

    /**
     * 根据参数ID查找BParam
     *
     * @param paramId 参数ID
     * @return
     */
    @Override
    public BParam getParamByCache(Long paramId) {
        if (null != paramId) {
            Object paramObj = ServiceUtil.util.getParamCache().get(paramId.toString());
            if (ObjectUtils.isEmpty(paramObj)) {
                log.error("查找param失败，id为{}", paramId);
                return null;
            }
            return JacksonUtil.parseObject(paramObj.toString(), BParam.class);
        }
        return null;
    }

    @Override
    public BParamData getHistoryParamData(Long telemetryPlanId, BParam param) {
        Object preParamData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID,
                param.getId().toString());
        if (preParamData == null) {
            return null;
        }
        BParamData historyParamData = JacksonUtil.parseObject(preParamData.toString(), BParamData.class);
        if (historyParamData == null) {
            return null;
        }
        /*不需要与上一圈进行比较，历史圈次和当前圈次不一致，直接返回空*/
        if (!param.getIsCompareWithPrevious() && !telemetryPlanId.equals(historyParamData.getTelemetryPlanId())) {
            return null;
        }
        return historyParamData;
    }

}
