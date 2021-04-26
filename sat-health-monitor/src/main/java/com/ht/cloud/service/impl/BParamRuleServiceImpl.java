package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.api.R;
import com.google.common.collect.Lists;

import cn.hutool.core.date.TimeInterval;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.math.BigDecimal;
import java.util.*;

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

    @Autowired
    IRUserParamService userParamService;

    @Autowired
    IRUserSubscribeService userSubscribeService;

    @Autowired
    IRUserMessageService messageService;
    @Autowired
    BParamRuleMapper paramRuleMapper;
    //初始化对象
    RUserMessage userMessage = new RUserMessage();
    RUserSubscribe userSubscribe = new RUserSubscribe();

    /**
     * 健康状态检查
     *
     * @param paramData
     */
    @Override
    public void startHealthCheck(BParamData paramData) {
        /*先取出参数ID与数据库进行比对,看数据库中是否有该参数对应的规则,
         如果有则判断paramValue是否为空,为空则跳过,不为空则进行判读*/
        Long paraId = paramData.getParamId();
        // 改为从Redis中取规则
        List<BParamRule> paramRuleList = this.lambdaQuery()
                .eq(BParamRule::getParamId, paraId).list();
        paramRuleList.forEach(paramRule -> {
            try {
                this.healthCheck(paramData, paramRule);
            } catch (Exception e) {
                log.error("健康状态检查异常!", e);
            }
        });

    }

    /**
     * 参数健康状态判读
     *
     * @param paramData
     * @param paramRule
     */
    @Override
    public void healthCheck(BParamData paramData, BParamRule paramRule) {
        Integer watcherType = paramRule.getRuleType();
        DingTalkMessage dingTalkMessage = null;
        switch (watcherType) {
            case RuleTypeConstant.THRESHOLD:// 超出阈值1
                dingTalkMessage = isParaValueOutOfRange(paramData, paramRule);
                break;
            case RuleTypeConstant.DESC_NORMAL:// 状态正确2
                dingTalkMessage = isParaValueInErrorStatus(paramData, paramRule);
                break;
            case RuleTypeConstant.DESC_ERROR:// 状态不正确3
                dingTalkMessage = isParaValueInErrorStatus(paramData, paramRule);
                break;
            case RuleTypeConstant.NO_CHANGE_OVER_TIME: //随时间无变化4
                dingTalkMessage = isParaValueInErrorChange(paramData, paramRule);
                break;
            case RuleTypeConstant.DECREASE_WITH_TIME://随时间递减5
                dingTalkMessage = combineCheck(paramData, paramRule);
                break;
            case RuleTypeConstant.INCREASE_WITH_TIME://随时间递增6
                dingTalkMessage = combineCheck(paramData, paramRule);
                break;
            case RuleTypeConstant.COMBINE_CHECK://联合计算7
                dingTalkMessage = doMath(paramData, paramRule);
            case RuleTypeConstant.MODULE_STACK:  //模加
                dingTalkMessage = moduleAddition(paramData, paramRule);
            default:
                break;
        }
        dingTalkMessage = combineCheck(paramData, paramRule);

        if (dingTalkMessage != null) {
            //判读完毕,将有异常的参数消息发送至MQ;
            WebSocketMessage msgInfo = new WebSocketMessage(dingTalkMessage.toString());
            ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo, String.valueOf(paramData.getSatelliteId()));
            //记录异常参数日志
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR, dingTalkMessage, null);
            ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_PARAM_CHECK_DATA_MSG, log);
            //查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户
            Long paraId = paramData.getParamId();
            List<RUserParam> userParams = userParamService.lambdaQuery().eq(RUserParam::getParamId, paraId).list();
            //拿到list,取出userId
            if (null != userParams) {
                Long userId = null;
                for (int i = 0; i < userParams.size(); i++) {
                    userId = userParams.get(i).getUserId();
                    //推送MQ
                    WebSocketMessage msgInfo1 = new WebSocketMessage(userId, dingTalkMessage.toString());
                    ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo1, userId.toString());
                }
                //将用户订阅信息分别放入message表和subscribe 表
                userMessage.setMessage(dingTalkMessage.toString());
                messageService.saveOrUpdate(userMessage);
                userSubscribe.setUserId(userId);
                userSubscribe.setMessageId(userMessage.getId());
                userSubscribeService.saveOrUpdate(userSubscribe);
            }
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        //发送消息队列
        Long satellieId = paramData.getSatelliteId();
        try {
            TimeInterval timer = DateUtil.timer();
            WebSocketMessage msgInfo = new WebSocketMessage(satellieId, JacksonUtil.toJsonString(paramData));
            ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo, String.valueOf(satellieId));
            log.info("耗时{}ms", timer.interval());
        } catch (Exception e) {
            log.error("发送参数数据失败", e);
        }
    }

    /**
     * paramRule类型为4 判断源码值是否含有模加类错误
     * @param paramData
     * @param paramRule
     * @return
     */
    private DingTalkMessage moduleAddition(BParamData paramData, BParamRule paramRule) {
        String ruleDesc = paramRule.getRuleDesc();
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
            return this.constructDingTalkMessage("模加类型异常", "参数:" + paramData.getParamId() + "模加类型异常", paramData.getSatelliteId());
        }
        return null;
    }

    /**
     * 关联规则判读
     *
     * @param paramData
     * @param bParamRule
     * @return
     */
    public DingTalkMessage combineCheck(BParamData paramData, BParamRule bParamRule) {
        String associatedRuleId = bParamRule.getAssociatedRuleId();
        if (!"".equals(associatedRuleId) || associatedRuleId == null) {
            List<String> paramRuleIds = Arrays.asList(associatedRuleId.split(","));
            List<BParamRule> paramRules = null;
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
                return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "关联判断异常", paramData.getSatelliteId());
            }
        }
        return null;
    }

    /**
     * paramRule类型为4/5/6 判断源码值是否含有随时间变化类错误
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
     * paramRule类型为2或3 判断源码值是否含有状态类错误
     */
    private DingTalkMessage isParaValueInErrorStatus(BParamData paramData, BParamRule bParamRule) {
        Integer ruleType = bParamRule.getRuleType();
        String ruleDesc = bParamRule.getRuleDesc();
        List<String> list = Arrays.asList(ruleDesc.split("\\|"));
        Double paraValue = paramData.getParamValue();
        if (!list.contains(paraValue) && ruleType != 2) {
            paramData.setErrorFlag((short) 2);
            return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "不等于正常值", paramData.getSatelliteId());
        } else if (list.contains(paraValue) && ruleType == 3) {
            paramData.setErrorFlag((short) 3);
            return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "等于异常值", paramData.getSatelliteId());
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

    /**
     * 自定义判断规则,数据库中有对应的paramid的规则即更新,没有则创建新的规则
     *
     * @param paramRule
     */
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

    private DingTalkMessage constructDingTalkMessage(String title, String content, Long satelliteId) {
        DingTalkMessage dingTalkMessage = new DingTalkMessage();
        dingTalkMessage.setTitle(title);
        dingTalkMessage.setContent(content);
        dingTalkMessage.setSatelliteId(satelliteId);
        return dingTalkMessage;
    }

    /**
     * 根据卫星ID 获取该卫星所有的参数判读规则
     *
     * @param satelliteId
     * @return
     */
    @Override
    public List<BParamRuleBO> getRuleBySatelliteId(Long satelliteId) {
        List<BParamRuleBO> paramRuleBOS = paramRuleMapper.getBySatelliteId(satelliteId);
        return paramRuleBOS;
    }
}
