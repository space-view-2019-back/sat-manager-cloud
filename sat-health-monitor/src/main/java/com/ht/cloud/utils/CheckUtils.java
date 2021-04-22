package com.ht.cloud.utils;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRedisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.management.Query;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.util.*;

@Slf4j
public class CheckUtils {
    @Autowired
    IRedisService redisService;
    @Autowired
    IBParamRuleService paramRuleService;

    public static void main(String[] args) {

    }

    /*关联规则判读*/
    public DingTalkMessage combineCheck(BParamData paramData, BParamRule bParamRule) {
        String associatedRuleId = bParamRule.getAssociatedRuleId();
        if (!"".equals(associatedRuleId) || associatedRuleId == null) {
            List<String> paramRuleIds = Arrays.asList(associatedRuleId.split(","));
            List<BParamRule> paramRules = null;
            for (String paramRuleId : paramRuleIds) {
                Long aLong = Long.valueOf(paramRuleId);
                paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, aLong).list();
                paramRules.add(0, bParamRule);
                boolean isHealthy = true;
                List<BParamRule> finalParamRules = paramRules;
                paramRules.forEach((paramRule) -> {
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
                            isParaValueOutOfRange(temp, bParamRule);
                            break;
                        case RuleTypeConstant.DESC_NORMAL:// 状态正常2
                            isParaValueInErrorStatus(temp, bParamRule);
                            break;
                        case RuleTypeConstant.DESC_ERROR:// 状态异常3
                            isParaValueInErrorStatus(temp, bParamRule);
                            break;
                        case RuleTypeConstant.NO_CHANGE_OVER_TIME:// 随时间无变化4
                            isParaValueInErrorChange(temp, bParamRule);
                            break;
                        case RuleTypeConstant.DECREASE_WITH_TIME:// 随时间递减5
                            isParaValueInErrorChange(temp, bParamRule);
                            break;
                        case RuleTypeConstant.INCREASE_WITH_TIME:// 随时间递增6
                            isParaValueInErrorChange(temp, bParamRule);
                            break;
                        case RuleTypeConstant.COMBINE_CHECK://联合计算7
                            doMath(paramData, paramRule);
                        default:
                            break;
                    }
                });
                isHealthy = false;
                return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "联合判断异常", paramData.getSatelliteId());
            }
        }
        return null;
    }

    /**
     * ERROR_WATCHER_TYPE为4 判断源码值是否含有随时间变化类错误
     */
    private DingTalkMessage isParaValueInErrorChange(BParamData paramData, BParamRule bParamRule) {
        Double paramValue = paramData.getParamValue();
        String paramId = bParamRule.getParamId().toString();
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
        String errorWatcherDesc = bParamRule.getRuleDesc();
        if ("5".equals(errorWatcherDesc) && (paramValue > historyParaValueNum)) {
            paramData.setErrorFlag((short) 5);
            return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "随时间递增", paramData.getSatelliteId());
        } else if ("4".equals(errorWatcherDesc) && (paramValue != historyParaValueNum) && (paramValue != 0)) {
            paramData.setErrorFlag((short) 4);
            return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "不等于历史值", paramData.getSatelliteId());
        } else if (("6".equals(errorWatcherDesc) && (paramValue < historyParaValueNum) && (paramValue != 0))) {
            paramData.setErrorFlag((short) 4);
            return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "随时间递减", paramData.getSatelliteId());
        }
        return null;
    }

    /**
     * ERROR_WATCHER_TYPE为2或3 判断源码值是否含有状态类错误
     */
    public  DingTalkMessage isParaValueInErrorStatus(BParamData paramData, BParamRule bParamRule) {
        Integer ruleType = bParamRule.getRuleType();
        String ruleDesc = bParamRule.getRuleDesc();
        List<String> list = Arrays.asList(ruleDesc.split("\\|"));
        Double paraValue = paramData.getParamValue();
        if (!list.contains(paraValue) && ruleType == 2) {
            paramData.setErrorFlag((short) 2);
            return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "状态异常", paramData.getSatelliteId());
        } else if (list.contains(paraValue) && ruleType == 3) {
            paramData.setErrorFlag((short) 3);
            return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "状态异常", paramData.getSatelliteId());
        }
        return null;
    }

    /**
     * 对paraValue的值进行判断 判断其是否超出范围
     */
    private DingTalkMessage isParaValueOutOfRange(BParamData paramData, BParamRule paramRule) {
        /* 判断其paraValue是否是数字 */
        Double paraValue = paramData.getParamValue();
        String[] split = paramRule.getRuleDesc().split(",");
        if (paraValue > Double.parseDouble(split[1]) || paraValue < Double.parseDouble(split[0])) {
            paramData.setErrorFlag((short) 1);
            //参数异常,发送钉钉消息通知
            return this.constructDingTalkMessage("阈值判读异常", "参数:" + paramData.getParamId() + "超出阈值", paramData.getSatelliteId());
        }
        return null;
    }

    /**
     * 使用用户规定的计算规则对参数进行计算
     */
    private DingTalkMessage doMath(BParamData paramData, BParamRule paramRule) {
        //接收用户传来的计算式字符串,先放入数据库
        String ruleDesc = paramRule.getRuleDesc();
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
        String[] split = paramRule.getErrorRange().split(",");
        //得出计算值与实际值的比值
        Double d = (Double) count / paramValue;
        if (d > Double.parseDouble(split[1]) || d < Double.parseDouble(split[0])) {
            paramData.setErrorFlag((short) 7);
            return this.constructDingTalkMessage("关联计算异常", "参数:" + paramData.getParamId() + "关联计算异常", paramData.getSatelliteId());
        }
        return null;
    }
    private DingTalkMessage constructDingTalkMessage(String title, String content, Long satelliteId) {
        DingTalkMessage dingTalkMessage = new DingTalkMessage();
        dingTalkMessage.setTitle(title);
        dingTalkMessage.setContent(content);
        dingTalkMessage.setSatelliteId(satelliteId);
        return dingTalkMessage;
    }
}
