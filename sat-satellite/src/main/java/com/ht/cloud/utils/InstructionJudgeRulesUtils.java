package com.ht.cloud.utils;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.contstant.RuleTypeConstant;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBInstructionRuleService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.math.BigDecimal;
import java.util.*;


@Slf4j
public class InstructionJudgeRulesUtils {

    private static Boolean isSuccess;
    @Autowired
    private static IBInstructionRuleService instructionRuleService;

    @Autowired
    private static IRedisService redisService;

    @Autowired
    private static ISTelemetryPlanInstructionLogService instructionLogService;
    @Autowired
    private static IRTelemetryPlanInstructionService irTelemetryPlanInstructionService;


    public static Boolean healthCheck(BParamData paramData, BInstructionRule instructionRule) {

        Integer ruleType = instructionRule.getRuleType();

        switch (ruleType) {
            case RuleTypeConstant.THRESHOLD:// 超出阈值1
                isSuccess = isParaValueOutOfRange(paramData, instructionRule);
                break;
            case RuleTypeConstant.DESC_NORMAL:// 状态正确2
                isSuccess = isParaValueInErrorStatus(paramData, instructionRule);
                break;
            case RuleTypeConstant.DESC_ERROR:// 状态不正确3
                isSuccess = isParaValueInErrorStatus(paramData, instructionRule);
                break;
            case RuleTypeConstant.NO_CHANGE_OVER_TIME: //随时间无变化4
                isSuccess = isParaValueInErrorChange(paramData, instructionRule);
                break;
            case RuleTypeConstant.DECREASE_WITH_TIME://随时间递减5
                isSuccess = combineCheck(paramData, instructionRule);
                break;
            case RuleTypeConstant.INCREASE_WITH_TIME://随时间递增6
                isSuccess = combineCheck(paramData, instructionRule);
                break;
            case RuleTypeConstant.COMBINE_CHECK://联合计算7
                isSuccess = doMath(paramData, instructionRule);
            case RuleTypeConstant.MODULE_STACK:  //模加
                isSuccess = moduleAddition(paramData, instructionRule);
            default:
                break;
        }
        return isSuccess;
    }


    /*关联规则判读*/
    public static Boolean combineCheck(BParamData paramData, BInstructionRule instructionRule) {
        String associatedRuleId = instructionRule.getAssociatedRuleId();
        if (!"".equals(associatedRuleId) || associatedRuleId == null) {
            List<String> paramRuleIds = Arrays.asList(associatedRuleId.split(","));
            List<BInstructionRule> instructionRules = null;
            for (String paramRuleId : paramRuleIds) {
                Long aLong = Long.valueOf(paramRuleId);
                instructionRules = instructionRuleService.lambdaQuery().in(BInstructionRule::getId, aLong).list();
                instructionRules.add(0, instructionRule);
                List<BInstructionRule> finalParamRules = instructionRules;
                instructionRules.forEach((paramRule) -> {
                    //从redis里面取最新的数据
                    BParamData dateFormRedis = (BParamData) redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMID, RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE);
                    //遍历判断是不是最新的数据
                    BParamData temp = paramData;
                    for (int i = 0; i < finalParamRules.size(); i++) {
                        if (i != 0) {
                            dateFormRedis = temp;
                        }
                    }
                    Integer ruleType = paramRule.getRuleType();
                    switch (ruleType) {
                        case RuleTypeConstant.THRESHOLD:// 超出阈值1
                            isParaValueOutOfRange(temp, instructionRule);
                            break;
                        case RuleTypeConstant.DESC_NORMAL:// 状态正常2
                            isParaValueInErrorStatus(temp, instructionRule);
                            break;
                        case RuleTypeConstant.DESC_ERROR:// 状态异常3
                            isParaValueInErrorStatus(temp, instructionRule);
                            break;
                        case RuleTypeConstant.NO_CHANGE_OVER_TIME:// 随时间无变化4
                            isParaValueInErrorChange(temp, instructionRule);
                            break;
                        case RuleTypeConstant.DECREASE_WITH_TIME:// 随时间递减5
                            isParaValueInErrorChange(temp, instructionRule);
                            break;
                        case RuleTypeConstant.INCREASE_WITH_TIME:// 随时间递增6
                            isParaValueInErrorChange(temp, instructionRule);
                            break;
                        case RuleTypeConstant.COMBINE_CHECK://联合计算7
                            doMath(paramData, instructionRule);
                        case RuleTypeConstant.MODULE_STACK:  //模加
                            moduleAddition(paramData, instructionRule);
                        default:
                            break;
                    }
                });
                return isSuccess = false;
                // return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "联合判断异常", paramData.getSatelliteId());
            }
        }
        return isSuccess;
    }

    //模加类型判断
    private static Boolean moduleAddition(BParamData paramData, BInstructionRule instructionRule) {
        String ruleDesc = instructionRule.getRuleDesc();
        String[] split = ruleDesc.split(",");
        //从redis中取出该参数历史值
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMID, paramData.getParamId().toString());
        Double hisValue = (Double) redisService.get(redisKey);
        Double preValue = paramData.getParamValue();
        BigDecimal p = new BigDecimal(Double.toString(preValue));
        BigDecimal h = new BigDecimal(Double.toString(hisValue));
        Double diffValue = p.subtract(h).doubleValue();
        Double diffValue1 = h.subtract(p).doubleValue();
        if ((preValue < Double.parseDouble(split[1])) || (preValue > Double.parseDouble(split[2]))
                || diffValue != Double.parseDouble(split[0]) || diffValue1 != Double.parseDouble(split[0])) {
            paramData.setErrorFlag((short) 8);
            return isSuccess = false;
        }
        return isSuccess;
    }

    /**
     * ERROR_WATCHER_TYPE为4 判断源码值是否含有随时间变化类错误
     */
    private static Boolean isParaValueInErrorChange(BParamData paramData, BInstructionRule instructionRule) {
        String ruleDesc = instructionRule.getRuleDesc();
        Double paramValue = paramData.getParamValue();
        String paramId = paramData.getParamId().toString();
        /* 若Map中不存在对应参数的工程值 则进行记录 */
        // 从redis中取历史值
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE, paramId);
        Double historyParaValueNum = (Double) redisService.get(redisKey);
        Double previousParamValue = paramData.getParamValue();
        if (previousParamValue == null) {/* 若参数没有历史值则把当前值作为历史值 */
            // paramValue放入redis
            redisService.set(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMID, RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE);
        }
        //判断
        if ("5".equals(ruleDesc) && (paramValue > historyParaValueNum)) {
            paramData.setErrorFlag((short) 5);
            return isSuccess = false;
            //return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "随时间递增", paramData.getSatelliteId());
        } else if ("4".equals(ruleDesc) && (paramValue != historyParaValueNum) && (paramValue != 0)) {
            paramData.setErrorFlag((short) 4);
            return isSuccess = false;
            //return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "不等于历史值", paramData.getSatelliteId());
        } else if (("6".equals(ruleDesc) && (paramValue < historyParaValueNum) && (paramValue != 0))) {
            paramData.setErrorFlag((short) 4);
            return isSuccess = false;
            //return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "随时间递减", paramData.getSatelliteId());
        }
        return isSuccess;
    }

    /**
     * ERROR_WATCHER_TYPE为2或3 判断源码值是否含有状态类错误
     */
    private static Boolean isParaValueInErrorStatus(BParamData paramData, BInstructionRule instructionRule) {
        String ruleDesc = instructionRule.getRuleDesc();
        Integer ruleType = instructionRule.getRuleType();
        List<String> list = Arrays.asList(ruleDesc.split("\\|"));
        Double paraValue = paramData.getParamValue();
        if (!list.contains(paraValue) && ruleType == 2) {
            paramData.setErrorFlag((short) 2);
            return isSuccess = false;
            // return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "状态异常", paramData.getSatelliteId());
        } else if (list.contains(paraValue) && ruleType == 3) {
            paramData.setErrorFlag((short) 3);
            return isSuccess = false;
            // return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "状态异常", paramData.getSatelliteId());
        }
        return isSuccess;
    }

    /**
     * 对paraValue的值进行判断 判断其是否超出范围
     */
    private static Boolean isParaValueOutOfRange(BParamData paramData, BInstructionRule instructionRule) {
        /* 判断其paraValue是否是数字 */
        Double paraValue = paramData.getParamValue();
        String ruleDesc = instructionRule.getRuleDesc();
        String[] split = ruleDesc.split(",");
        if (paraValue > Double.parseDouble(split[1]) || paraValue < Double.parseDouble(split[0])) {
            paramData.setErrorFlag((short) 1);
            //参数异常,发送钉钉消息通知
            return isSuccess = false;
            //return this.constructDingTalkMessage("阈值判读异常", "参数:" + paramData.getParamId() + "超出阈值", paramData.getSatelliteId());
        }
        return isSuccess;
    }

    /**
     * 使用用户规定的计算规则对参数进行计算
     */
    private static Boolean doMath(BParamData paramData, BInstructionRule instructionRule) {
        //接收用户传来的计算式字符串,先放入数据库
        String ruleDesc = instructionRule.getRuleDesc();
        // String ruleDesc = "ns027+ns029*ns031/ns033";
        BParamRule bParamRule = new BParamRule();
        bParamRule.setRuleDesc(ruleDesc);
        bParamRule.setRuleType(7);
        bParamRule.setParamId(bParamRule.getParamId());
        //获得value
        Double paramValue = paramData.getParamValue();
        //取出算式中包含的参数代号
        String[] paramCode = RegexUtil.getNumAndLetter(ruleDesc);
        //获取参数对应的value,并替换掉算式中对应的参数code//
        HashMap<String, Double> stringDoubleHashMap = new HashMap<>();
        for (int i = 0; i < paramCode.length; i++) {
            ruleDesc = ruleDesc.replace(paramCode[i], redisService.get(paramCode[i]).toString());
        }
        Iterator<Map.Entry<String, Double>> iterator = stringDoubleHashMap.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Double> entry = iterator.next();
            System.out.println("Key = " + entry.getKey() + ", Value = " + entry.getValue());
        }
        //引入eval函数计算引擎进行计算,参数实际值要与计算值得偏差在指定范围内,否则为异常,添加errorFalg= 7
        ScriptEngineManager manager = new ScriptEngineManager();
        ScriptEngine se = manager.getEngineByName("js");
        Object count = null;
        try {
            count = se.eval(ruleDesc);
        } catch (ScriptException e) {
            log.error("", e);
        }
        //计算值的允许范围
        String[] split = instructionRule.getErrorRange().split(",");
        //得出计算值与实际值的比值
        Double d = (Double) count / paramValue;
        if (d > Double.parseDouble(split[1]) || d < Double.parseDouble(split[0])) {
            paramData.setErrorFlag((short) 7);
            return isSuccess = false;
            //return this.constructDingTalkMessage("关联计算异常", "参数:" + paramData.getParamId() + "关联计算异常", paramData.getSatelliteId());
        }
        return isSuccess;
    }

}
