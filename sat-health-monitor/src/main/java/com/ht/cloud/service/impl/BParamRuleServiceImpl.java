package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.dao.mapper.BParamRuleMapper;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.script.ScriptEngine;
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
@Async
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

    @Autowired
    IBSatelliteService satelliteService;

    /**
     * 参数健康状态判读
     *
     * @param paramData
     * @param paramRule
     */
    @Async
    @Override
    public void healthCheck(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule paramRule) {
        Integer watcherType = paramRule.getRuleType();
        DingTalkMessage dingTalkMessage = null;
        switch (watcherType) {
            case RuleTypeConstant.THRESHOLD:// 超出阈值1
                dingTalkMessage = isParaValueOutOfRange(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.DESC_NORMAL:// 状态正确2
                dingTalkMessage = isParaValueInErrorStatus(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.DESC_ERROR:// 状态不正确3
                dingTalkMessage = isParaValueInErrorStatus(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.NO_CHANGE_OVER_TIME: //随时间无变化4
                dingTalkMessage = isParaValueInErrorChange(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.DECREASE_WITH_TIME://随时间递减5
                dingTalkMessage = isParaValueInErrorChange(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.INCREASE_WITH_TIME://随时间递增6
                dingTalkMessage = isParaValueInErrorChange(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.COMBINE_CHECK://联合计算7
                dingTalkMessage = doMath(bParam, satellite, paramData, paramRule);
                break;
            case RuleTypeConstant.MODULE_STACK:  //模加 8
                dingTalkMessage = moduleAddition(bParam, satellite, paramData, paramRule);
                break;
            default:
                break;
        }
        dingTalkMessage = combineCheck(bParam, satellite, paramData, paramRule);
        //判读结束后,需要进行  发送日志 数据入库(userMessage表,subscribe表)  发送websocket三项操作,需开启多线程操作
        if (dingTalkMessage != null) {
            DingTalkMessage finalDingTalkMessage = dingTalkMessage;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    //记录异常参数日志
                    SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR, finalDingTalkMessage, paramData.getParamId(), paramData.getSatelliteId());
                    ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
                }
            }).start();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    //查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户
                    Long paraId = paramData.getParamId();
                    List<RUserParam> userParams = userParamService.lambdaQuery().eq(RUserParam::getParamId, paraId).list();
                    //拿到list,取出userId
                    if (CollectionUtil.isNotEmpty(userParams)) {
                        Long userId = null;
                        for (int i = 0; i < userParams.size(); i++) {
                            userId = userParams.get(i).getUserId();
                            ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG, JacksonUtil.toJsonString(finalDingTalkMessage));
                            //推送MQ
                            // WebSocketMessage msgInfo1 = new WebSocketMessage(WebSocketPushEnum.USER, userId, dingTalkMessage.toString());
                            // ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo1, userId.toString());
                        }
                        //生成用户订阅的消息,放入message表
                        RUserMessage userMessage = new RUserMessage();
                        userMessage.setMessage(finalDingTalkMessage.getContent());
                        userMessage.setTitle(finalDingTalkMessage.getTitle());
                        messageService.saveOrUpdate(userMessage);

                        //将生成消息的id和用户id放入subscribe表
                        RUserSubscribe userSubscribe = new RUserSubscribe();
                        userSubscribe.setUserId(userId);
                        userSubscribe.setMessageId(userMessage.getId());
                        userSubscribeService.saveOrUpdate(userSubscribe);

                        //向用户推送用户订阅信息
                        WebSocketMessage websocketMsg = new WebSocketMessage(WebSocketPushEnum.USER, paramData.getParamId(), JacksonUtil.toJsonString(paramData));
                        ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, websocketMsg);
                    }
                }
            }).start();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    //异步发送参数判读信息
                    WebSocketMessage paramWebsocketMsg = new WebSocketMessage(WebSocketPushEnum.PARAM, paramData.getParamId(), JacksonUtil.toJsonString(paramData));
                    ServiceUtil.serviceUtil.rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, paramWebsocketMsg, new SendCallback() {
                        @Override
                        public void onSuccess(SendResult sendResult) {
                            log.info("send successful");
                        }

                        @Override
                        public void onException(Throwable e) {
                            log.error("send fail;{}", e.getMessage());
                        }
                    });
                }
            }).start();
        }
        bParamDataMapper.insert(paramData);
    }

    /**
     * 关联规则判读
     *
     * @param paramData
     * @param bParamRule
     * @return
     */
    private DingTalkMessage combineCheck(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule bParamRule) {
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
                    Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramData.getParamId().toString());
                    List<BParamData> dataList = JacksonUtil.parseObject(paraDataJson.toString(), new TypeReference<List<BParamData>>() {
                    });
                    BParamData dateFormRedis = null;
                    for (BParamData bParamData : dataList) {
                        dateFormRedis = bParamData;
                    }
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
                            isParaValueOutOfRange(bParam, satellite, temp, bParamRule);
                            break;
                        case RuleTypeConstant.DESC_NORMAL:// 状态正常2
                            isParaValueInErrorStatus(bParam, satellite, temp, bParamRule);
                            break;
                        case RuleTypeConstant.DESC_ERROR:// 状态异常3
                            isParaValueInErrorStatus(bParam, satellite, temp, bParamRule);
                            break;
                        case RuleTypeConstant.NO_CHANGE_OVER_TIME:// 随时间无变化4
                            isParaValueInErrorChange(bParam, satellite, temp, bParamRule);
                            break;
                        case RuleTypeConstant.DECREASE_WITH_TIME:// 随时间递减5
                            isParaValueInErrorChange(bParam, satellite, temp, bParamRule);
                            break;
                        case RuleTypeConstant.INCREASE_WITH_TIME:// 随时间递增6
                            isParaValueInErrorChange(bParam, satellite, temp, bParamRule);
                            break;
                        case RuleTypeConstant.COMBINE_CHECK://联合计算7
                            doMath(bParam, satellite, paramData, paramRule);
                        default:
                            break;
                    }
                });
                isHealthy = false;
                return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")超出门限:") + "\n\n"
                        + "源码值：" + paramData.getRawValue() + "\n\n"
                        + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                        + "关联参数" + bParamRule.getAssociatedParamId(), paramData.getSatelliteId());
            }
        }
        return null;
    }

    /**
     * 类型为1 判断阈值 判断其是否超出范围
     */
    private DingTalkMessage isParaValueOutOfRange(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule paramRule) {
        //判断paramvalue是否是数字;
        Number value = paramData.getParamValue();
        String[] split = paramRule.getRuleDesc().split(",");
        Double min = Double.parseDouble(split[0]);
        Double max = Double.parseDouble(split[1]);
        boolean a = ParamValidateUtil.validateThreshold(value, min, max);
        if (!a) {
            paramData.setErrorFlag((short) 1);
            //获取卫星名
            return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")超出门限:") + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                    + "阈值范围：(" + min + "," + max + ")", paramData.getSatelliteId());
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        return null;
    }

    /**
     * paramRule类型为2或3 判断源码值是否含有状态类错误
     */
    private DingTalkMessage isParaValueInErrorStatus(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule bParamRule) {
        Number value = paramData.getParamValue();
        Integer ruleType = bParamRule.getRuleType();
        if (ruleType == 2) {
            String[] normalValues = bParamRule.getRuleDesc().split(",");
            boolean a = ParamValidateUtil.validateNormalStatus(value.intValue(), normalValues);
            if (a) {
                paramData.setErrorFlag((short) 2);
                return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")不等于正常值:") + "\n\n"
                        + "源码值：" + paramData.getRawValue() + "\n\n"
                        + "工程值：" + paramData.getParamValueDetail(), paramData.getSatelliteId());
            }
        } else if (ruleType == 3) {
            String[] abnormalStatus = bParamRule.getRuleDesc().split(",");
            boolean a = ParamValidateUtil.validateAbnormalStatus(value.intValue(), abnormalStatus);
            if (!a) {
                paramData.setErrorFlag((short) 3);
                return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")等于异常值:") + "\n\n"
                        + "源码值：" + paramData.getRawValue() + "\n\n"
                        + "工程值：" + paramData.getParamValueDetail(), paramData.getSatelliteId());
            }
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        return null;
    }

    /**
     * paramRule类型为4/5/6 判断源码值是否含有随时间变化类错误
     */
    private DingTalkMessage isParaValueInErrorChange(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule bParamRule) {
        Long paramId = paramData.getParamId();
        /* 若Map中不存在对应参数的工程值 则进行记录 */
        // 从redis中取历史值
        Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId.toString());
        BParamData bParamData = JacksonUtil.parseObject(paraDataJson.toString(), BParamData.class);
        Double preValue = bParamData.getParamValue();
        Double currentValue = paramData.getParamValue();
        if (preValue == null) {
            /* 若参数没有历史值则把当前值作为历史值 */
            redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId.toString(), JacksonUtil.toJsonString(paramData));
        }
        //判断
        Integer type = bParamRule.getRuleType();
        if (type == 4) {
            boolean unchanged = ParamValidateUtil.validateUnchanged(preValue, currentValue);
            if (!unchanged) {
                paramData.setErrorFlag((short) 4);
            }
        } else if (type == 5) {
            boolean decrease = ParamValidateUtil.validateDecrease(preValue, currentValue);
            if (!decrease) {
                paramData.setErrorFlag((short) 5);
            }
        } else if (type == 6) {
            boolean increase = ParamValidateUtil.validateIncrease(preValue, currentValue);
            if (!increase) {
                paramData.setErrorFlag((short) 6);
            }
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        String errorWatcherDesc = String.valueOf(bParamData.getErrorFlag());
        String info = "";
        if ("5".equals(errorWatcherDesc)) {
            info = "数值减小";
        } else if ("4".equals(errorWatcherDesc)) {
            info = "保持不变";
        } else if ("6".equals(errorWatcherDesc)) {
            info = "数值增大";
        }
        return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")随时间变化错误:") + "\n\n"
                + "源码值：" + paramData.getRawValue() + "\n\n"
                + "上次工程值：" + preValue + "\n\n"
                + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                + "变化：" + preValue + "->" + currentValue + "\n\n"
                + "正常随时间变化：" + info, paramData.getSatelliteId());
    }

    /**
     * 使用用户规定的计算规则对参数进行计算
     *
     * @param paramData 参数值
     * @param paramRule 参数判读规则
     * @return DingTalkMessage 钉钉消息
     */
    private DingTalkMessage doMath(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule paramRule) {
        //获得value
        Number targetValue = paramData.getParamValue();
        //获取计算式内容
        String algorithm = paramRule.getRuleDesc();
        //获取error_range
        Double range = Double.parseDouble(paramRule.getErrorRange());
        //取出算式中包含的参数代号
        String[] paramCode = RegexUtil.getNumAndLetter(algorithm);
        //获取参数对应的value,并替换掉算式中对应的参数code//
        HashMap<String, Double> stringDoubleHashMap = new HashMap<>();
        for (int i = 0; i < paramCode.length; i++) {
            algorithm = algorithm.replace(paramCode[i], redisService.get(paramCode[i]).toString());
        }
        Iterator<Map.Entry<String, Double>> iterator = stringDoubleHashMap.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Double> entry = iterator.next();
            System.out.println("Key = " + entry.getKey() + ", Value = " + entry.getValue());
        }
        boolean Calculation = ParamValidateUtil.validateAlgorithmicCalculation(targetValue, algorithm, range);

        if (!Calculation) {
            paramData.setErrorFlag((short) 7);
            return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")计算异常:") + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                    + "计算方式：" + algorithm + "\n\n"
                    + "计算结果偏差范围：" + range, paramData.getSatelliteId());
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        return null;
    }

    /**
     * paramRule类型为8 判断模加类型
     *
     * @param paramData
     * @param paramRule
     * @return * @param addend       加数
     * * @param circleNum    模值
     */
    private DingTalkMessage moduleAddition(BParam bParam, BSatellite satellite, BParamData paramData, BParamRule paramRule) {
        //获取历史值
        Long paramId = paramData.getParamId();
        Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId.toString());
        BParamData bParamData = JacksonUtil.parseObject(paraDataJson.toString(), BParamData.class);
        Double preValue = bParamData.getParamValue();
        if (preValue == null) {
            /* 若参数没有历史值则把当前值作为历史值 */
            redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId.toString(), JacksonUtil.toJsonString(paramData));
        }
        Double currentValue = paramData.getParamValue();
        String ruleDesc = paramRule.getRuleDesc();
        String[] split = ruleDesc.split(",");
        Long addend = Long.getLong(split[0]);
        Long circleNum = Long.getLong(split[2]);
        boolean modularAddition = ParamValidateUtil.validateModularAddition(preValue, currentValue, addend, circleNum);
        if (!modularAddition) {
            paramData.setErrorFlag((short) 8);
            return this.constructDingTalkMessage(satellite.getCnName(), MarkdownUtil.generateBoldContent(bParam.getParaName() + "(" + bParam.getParaCode() + ")模加类型异常:") + "\n\n"
                    + "源码值：" + paramData.getRawValue() + "\n\n"
                    + "工程值：" + paramData.getParamValueDetail() + "\n\n"
                    + "正常值范围：(" + Long.getLong(split[1]) + "," + Long.getLong(split[2]) + ")" + "\n\n"
                    + "与历史值差值：" + Long.getLong(split[0]), paramData.getSatelliteId());
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        return null;
    }

    /**
     * 初始化钉钉消息
     *
     * @param title
     * @param content
     * @param satelliteId
     * @return
     */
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
