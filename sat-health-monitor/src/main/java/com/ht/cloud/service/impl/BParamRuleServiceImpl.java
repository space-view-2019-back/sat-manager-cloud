package com.ht.cloud.service.impl;

import cn.hutool.core.date.TimeInterval;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.util.*;
import java.util.concurrent.CountDownLatch;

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
public class BParamRuleServiceImpl extends ServiceImpl<BParamRuleMapper, BParamRule> implements IBParamRuleService {

    @Autowired
    private BParamDataMapper bParamDataMapper;

    @Autowired
    IRedisService redisService;

    @Override
    public void healthCheck(BParamData bParamData, BParamRule paramRule) {
        Integer watcherType = paramRule.getRuleType();

        switch (watcherType) {
            case RuleTypeConstant.THRESHOLD:// 超出阈值1
                isParaValueOutOfRange(bParamData, paramRule);
                break;
            case RuleTypeConstant.DESC_NORMAL:// 状态正确2
                isParaValueInErrorStatus(bParamData, paramRule);
                break;
            case RuleTypeConstant.DESC_ERROR:// 状态不正确3
                isParaValueInErrorStatus(bParamData, paramRule);
                break;
            case RuleTypeConstant.NO_CHANGE_OVER_TIME: //随时间无变化4
                isParaValueInErrorChange(bParamData, paramRule);
                break;
            case RuleTypeConstant.DECREASE_WITH_TIME://随时间递减5
                combineCheck(bParamData, paramRule);
                break;
            case RuleTypeConstant.INCREASE_WITH_TIME://随时间递增6
                combineCheck(bParamData, paramRule);
                break;
            case RuleTypeConstant.COMBINE_CHECK://联合计算7
                doMath(bParamData, paramRule);
            default:
                break;
        }
        combineCheck(bParamData, paramRule);
        //将数据放入数据库
        bParamDataMapper.insert(bParamData);
        //发送消息队列
        Long satellieId = bParamData.getSatelliteId();
        //WebSocketMessage msgInfo = new WebSocketMessage(satellieId, JacksonUtil.toJsonString(bParamData));
        int len = 100000;
        CountDownLatch countDownLatch = new CountDownLatch(len);
        try {
            TimeInterval timer = DateUtil.timer();
            for (int i = 0; i < len; i++) {
                //Executors.newFixedThreadPool(20).execute(() -> {
//                    bParamData.setSatelliteId((long)i);
                WebSocketMessage msgInfo = new WebSocketMessage(satellieId, JacksonUtil.toJsonString(bParamData));
                ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo);
//
                countDownLatch.countDown();
                //});
            }
//            for (int i = 0; i < len; i++) {
//                bParamData.setSatelliteId((long) i);
//                WebSocketMessage msgInfo = new WebSocketMessage(satellieId, JacksonUtil.toJsonString(bParamData));
//                ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo, String.valueOf(i));
//                countDownLatch.countDown();
//            }
//            countDownLatch.await();
            log.info("耗时{}ms", timer.interval());
        } catch (Exception e) {
            log.error(e.getMessage());
            log.info("发送参数数据失败");
        }
    }


    /*关联规则判读*/
    public List<BParamRule> combineCheck(BParamData bParamData, BParamRule bParamRule) {
        String associatedRuleId = bParamRule.getAssociatedRuleId();
        if (!"".equals(associatedRuleId) || associatedRuleId == null) {
            List<String> paramRuleIds = Arrays.asList(associatedRuleId.split(","));
            List<BParamRule> paramRules = null;
    /*    for (BParamRule paramRule : paramRules) {
            paramRule.setParamValue(bParamData.getParamValue());
        }*/
            for (String paramRuleId : paramRuleIds) {
                Long aLong = Long.valueOf(paramRuleId);
                paramRules = this.lambdaQuery().in(BParamRule::getId, aLong).list();
                paramRules.add(0, bParamRule);
                boolean isHealthy = true;
                List<BParamRule> finalParamRules = paramRules;
                paramRules.forEach((paramRule) -> {
                    //从redis里面取最新的数据
                    BParamData dateFormRedis = (BParamData) redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMID, RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE);
                    //遍历判断是不是最新的数据
                    BParamData temp = bParamData;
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
                            doMath(bParamData, paramRule);
                        default:
                            break;
                    }
                });
                isHealthy = false;
                return paramRules;
            }
        }
        return null;
    }

    /**
     * ERROR_WATCHER_TYPE为4 判断源码值是否含有随时间变化类错误
     */
    private void isParaValueInErrorChange(BParamData paramData, BParamRule bParamRule) {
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
        if (("5".equals(errorWatcherDesc) && (paramValue > historyParaValueNum))
                || ("4".equals(errorWatcherDesc) && (paramValue != historyParaValueNum) && (paramValue != 0))
                || ("6".equals(errorWatcherDesc) && (paramValue < historyParaValueNum) && (paramValue != 0))) {
            //paramData.setPreviousParaValue(historyParaValueNum + "");
            paramData.setErrorFlag((short) 3);
        }
    }

    /**
     * ERROR_WATCHER_TYPE为2或3 判断源码值是否含有状态类错误
     */
    private void isParaValueInErrorStatus(BParamData bParamData, BParamRule bParamRule) {
        Integer ruleType = bParamRule.getRuleType();
        String ruleDesc = bParamRule.getRuleDesc();
        List<String> list = Arrays.asList(ruleDesc.split("\\|"));
        Double paraValue = bParamData.getParamValue();
        if (!list.contains(paraValue) && ruleType == 2) {
            bParamData.setErrorFlag((short) 2);
        } else if (list.contains(paraValue) && ruleType == 3) {
            bParamData.setErrorFlag((short) 3);
        }
    }

    /**
     * 对paraValue的值进行判断 判断其是否超出范围
     */
    private void isParaValueOutOfRange(BParamData paramData, BParamRule paramRule) {
        /* 判断其paraValue是否是数字 */
        Double paraValue = paramData.getParamValue();
        String[] split = paramRule.getRuleDesc().split(",");
        if (paraValue > Double.parseDouble(split[1]) || paraValue < Double.parseDouble(split[0])) {
            paramData.setErrorFlag((short) 1);
        }
    }

    /**
     * 使用用户规定的计算规则对参数进行计算
     */
    private void doMath(BParamData paramData, BParamRule paramRule) {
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
        }
    }

    //自定义判断规则,数据库中有对应的paramid的规则即更新,没有则创建新的规则
    @Override
    public void setRules(BParamRule paramRule) {
        Integer ruleType = paramRule.getRuleType();
        Long paramId = paramRule.getParamId();
        String associatedParamId = paramRule.getAssociatedParamId();
        String associatedRuleId = paramRule.getAssociatedRuleId();
        if (null != ruleType && null != paramId) {
            paramRule.setAssociatedParamId(associatedParamId);
            paramRule.setAssociatedRuleId(associatedRuleId);
        } else {
            paramRule.setParamId(paramId);
            paramRule.setRuleType(ruleType);
            paramRule.setAssociatedParamId(associatedParamId);
            paramRule.setAssociatedRuleId(associatedRuleId);
        }
        return;
    }
}
