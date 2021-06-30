package com.ht.cloud.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.ParamValidateEnum;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRUserMessageService;
import com.ht.cloud.service.IRUserParamService;
import com.ht.cloud.service.IRUserSubscribeService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.ParamValidateUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.vo.HealthCheckDetail;
import com.ht.cloud.vo.HealthCheckResult;

import cn.hutool.core.util.StrUtil;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Service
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

    
    /**
     * 参数健康状态判读
     *
     * @param satellite
     * @param
     */
    @Override
    public HealthCheckResult healthCheck(Boolean isAssociated,BSatellite satellite, BParam param, BParamData paramData, List<BParamRule> paramRuleList) {
        HealthCheckResult healthCheckResult = new HealthCheckResult(paramData);
        boolean showErrorMsg = false;
        for (BParamRule paramRule : paramRuleList) {
           /* 若参数只用于关联判断，在非关联计算中，应该直接跳过*/
            if(!isAssociated && paramRule.getIsAssociated()) {
                continue;
            }
            /* 若常规判断正常，则进行关联判断 */
            boolean hasAssociatedRule = StrUtil.isNotBlank(paramRule.getAssociateRuleId());
            if (hasAssociatedRule) {
                showErrorMsg = this.combineCheck(satellite, paramRule.getAssociateRuleId());
            }
            switch (paramRule.getRuleType()) {
                case RuleTypeConstant.THRESHOLD:// 超出阈值1
                    healthCheckResult.addCheckDetail(isParaValueOutOfRange(showErrorMsg,param, paramData, paramRule));
                    break;
                case RuleTypeConstant.DESC_NORMAL:// 状态正确2
                case RuleTypeConstant.DESC_ERROR:// 状态不正确3
                    healthCheckResult.addCheckDetail(isParaValueInErrorStatus(showErrorMsg,param, paramData, paramRule));
                    break;
                case RuleTypeConstant.NO_CHANGE_OVER_TIME: //随时间无变化4
                case RuleTypeConstant.DECREASE_WITH_TIME://随时间递减5
                case RuleTypeConstant.INCREASE_WITH_TIME://随时间递增6
                    healthCheckResult.addCheckDetail(isParaValueInErrorChange(showErrorMsg,param, paramData, paramRule));
                    break;
                case RuleTypeConstant.COMBINE_CHECK://联合计算7
                    healthCheckResult.addCheckDetail( doMath(showErrorMsg,param, paramData, paramRule));
                    break;
                default:
            }
        }
        return healthCheckResult;
    }

    /**
     * 都满足条件，才会报警
     * @param satellite
     * @param associatedRuleId
     * @return
     */
    private Boolean combineCheck(BSatellite satellite, String associatedRuleId) {
        HealthCheckResult combineCheckResult = new HealthCheckResult(null);
        List<Long> paramRuleIds = Arrays.asList(associatedRuleId.split(",")).stream().map(e -> Long.parseLong(e.toString())).collect(Collectors.toList());
        List<BParamRule> paramRules = this.lambdaQuery().in(BParamRule::getId, paramRuleIds).eq(BParamRule::getIsAssociated, true).list();
        for (BParamRule paramRule : paramRules) {
            /* 从redis中取历史值,若无历史值则将最新值放入redis并直接返回 */
            Object preParamData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramRule.getParamId().toString());
            if (preParamData == null) {
                combineCheckResult.addCheckDetail(new HealthCheckDetail());
                continue;
            }
            BParamData bParamData = JacksonUtil.parseObject(preParamData.toString(), BParamData.class);
            // 获取对应的参数信息
            BParam bParam = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,
                    paramRule.getParamId().toString()).toString(), BParam.class);
            List<BParamRule> paramRuleList = new ArrayList<>();
            paramRuleList.add(paramRule);
            HealthCheckResult checkRet =  healthCheck(true,satellite, bParam, bParamData, paramRuleList);
            if(!checkRet.getCheckDtlList().isEmpty()) {
                combineCheckResult.addCheckDetail(checkRet.getCheckDtlList().get(0));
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
    private HealthCheckDetail isParaValueOutOfRange(boolean showErrorMsg,BParam bParam, BParamData paramData, BParamRule paramRule) {
        String[] split = paramRule.getRuleDesc().split(",");
        boolean isValid = ParamValidateUtil.validateThreshold(showErrorMsg,paramData.getParamValue().toString(), split[0], split[1]);
        if (!isValid) {
            String errorMsg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")超出门限:") + "\n\n"
                    + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                    + "阈值范围：(" + split[0] + "," + split[1] + ")";
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), errorMsg);
            return new HealthCheckDetail(ParamValidateEnum.THRESHOLD_ERROR, errorMsg, paramRule);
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
    private HealthCheckDetail isParaValueInErrorStatus(boolean showErrorMsg,BParam bParam, BParamData paramData, BParamRule paramRule) {
        String errorMsg = "";
        Double paramValue = paramData.getParamValue();
        Integer ruleType = paramRule.getRuleType();
        String[] split = paramRule.getRuleDesc().split(",");
        boolean isValid;
        if (ruleType == 2) {
            isValid = ParamValidateUtil.validateNormalStatus(showErrorMsg,paramValue.intValue(), split);
            if (isValid) {
                return null;
            }
            errorMsg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")状态异常:工程值不为正常值") + "\n\n"
                    + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "正常值:" + paramRule.getRuleDesc() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail();
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), errorMsg);
        } else {
            isValid = ParamValidateUtil.validateAbnormalStatus(showErrorMsg,paramValue.intValue(), split);
            if (isValid) {
                return null;
            }
            errorMsg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")状态异常:工程值为异常值") + "\n\n"
                    + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "异常值:" + paramRule.getRuleDesc() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail();
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), errorMsg);
        }
        return new HealthCheckDetail(ParamValidateEnum.NORMAL_STATUS_ERROR, errorMsg, paramRule);
    }

    /**
     * paramRule类型为4/5/6 判断源码值是否含有随时间变化类错误
     *
     * @param bParam    参数信息
     * @param paramData 数据
     * @param paramRule 规则
     * @return 判读消息
     */
    private HealthCheckDetail isParaValueInErrorChange(boolean showErrorMsg,BParam bParam, BParamData paramData, BParamRule paramRule) {
        Long paramId = paramData.getParamId();
        /* 从redis中取历史值,若无历史值则将最新值放入redis并直接返回 */
        Object preParamData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId.toString());
        if (preParamData == null) {
            return null;
        }
        BParamData bParamData = JacksonUtil.parseObject(preParamData.toString(), BParamData.class);
        Double preValue = bParamData.getParamValue();
        Double currentValue = paramData.getParamValue();

        /* 防止数值显示为科学记数法 */
        String preValueDisplay = new BigDecimal(preValue).setScale(4, BigDecimal.ROUND_HALF_DOWN).toString(); // 保留到4位小数点
        if (preValueDisplay.endsWith(".0000")) {//  若值无小数，则去掉.0
            preValueDisplay = preValueDisplay.substring(0, preValueDisplay.length() - 5);
        }
        String currentValueDisplay = new BigDecimal(currentValue).setScale(4, BigDecimal.ROUND_HALF_DOWN).toString(); // 保留到4位小数点
        if (currentValueDisplay.endsWith(".0000")) {//  若值无小数，则去掉.0
            currentValueDisplay = currentValueDisplay.substring(0, currentValueDisplay.length() - 5);
        }

        /* 判断 */
        String msg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")随时间变化错误:") + "\n\n"
                + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n"
                + "源码值：" + paramData.getRawValue() + "\n\n"
                + "上次工程值：" + preValueDisplay + "\n\n"
                + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                + "变化：" + preValueDisplay + "->" + currentValueDisplay + "\n\n"
                + "正常随时间变化：";
        Boolean isValid;
        switch (paramRule.getRuleType()) {
            case 4:
                isValid = ParamValidateUtil.validateUnchanged(showErrorMsg,preValue, currentValue);
                if (isValid) {
                    return null;
                }
                // log.info("error :参数id:{}, 异常类型{}, message:{}", paramId, paramRule.getRuleType(), msg + "保持不变");
                return new HealthCheckDetail(ParamValidateEnum.UNCHANGED_ERROR, msg + "随时间不变", paramRule);
            case 5:
                isValid = ParamValidateUtil.validateDecrease(showErrorMsg,preValue, currentValue);
                if (isValid) {
                    return null;
                }
                // log.info("error :参数id:{}, 异常类型{}, message:{}", paramId, paramRule.getRuleType(), msg + "数值减小");
                return new HealthCheckDetail(ParamValidateEnum.DECREASE_ERROR, msg + "随时间减小", paramRule);
            case 6:
                isValid = ParamValidateUtil.validateIncrease(showErrorMsg,preValue, currentValue);
                if (isValid) {
                    return null;
                }
                // log.info("error :参数id:{}, 异常类型{}, message:{}", paramId, paramRule.getRuleType(), msg + "数值增大");
                return new HealthCheckDetail(ParamValidateEnum.INCREASE_ERROR, msg + "随时间增大", paramRule);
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

    private HealthCheckDetail doMath(boolean showErrorMsg,BParam bParam, BParamData paramData, BParamRule paramRule) {
        //获得value
        Double targetValue = paramData.getParamValue();
        //获取计算式内容
        String algorithm = paramRule.getRuleDesc();
        //获取error_range
        Double range = Double.parseDouble(paramRule.getErrorRange());
        //取出算式中包含的参数代号
        String[] paramIdArr = RegexUtil.getNumAndLetter(algorithm);
        /* 获取参数对应的value,并替换掉算式中对应的参数code */
        for (int i = 0, len = paramIdArr.length; i < len; i++) {
            Object preParamData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramIdArr[i]);
            if (preParamData == null) {
                return null;
            }
            BParamData bParamData = JacksonUtil.parseObject(preParamData.toString(), BParamData.class);

            algorithm = algorithm.replace(paramIdArr[i], bParamData.getParamValue().toString());
        }

        boolean Calculation = ParamValidateUtil.validateAlgorithmicCalculation(targetValue, algorithm, range);
        if (!Calculation) {
            String msg = MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")计算异常:") + "\n\n"
                    + "星上时间：" + DateUtil.formatByDefault(paramData.getSatelliteTime()) + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                    + "计算公式：" + algorithm + "\n\n"
                    + "允许最小偏差范围：" + range;
            // log.info("error :参数id:{}, 异常类型{}, message:{}", bParam.getId(), paramRule.getRuleType(), msg);
            return new HealthCheckDetail(ParamValidateEnum.ALGORITHMIC_ERROR, msg, paramRule);
        }
        return null;
    }
}