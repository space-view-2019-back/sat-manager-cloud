package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.TimeInterval;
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
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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
        Long satelliteId = paramData.getSatelliteId();
        // 取出参数对应的判读规则
        //String redisKey = String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_SATELLITEID, satelliteId);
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
        if (paramData.getDelayFlag()){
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
                    break;
                case RuleTypeConstant.MODULE_STACK:  //模加 8
                    dingTalkMessage = moduleAddition(paramData, paramRule);
                    break;
                default:
                    break;
            }
        }
        //dingTalkMessage = combineCheck(paramData, paramRule);
        if (dingTalkMessage != null) {
            //记录异常参数日志
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.PARAM_CHECK_ERROR, dingTalkMessage, paramData.getParamId(), paramData.getSatelliteId());
            ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
            //查询参数订阅者,如果参数有用户订阅,通过webSocket将信息推送给用户
            Long paraId = paramData.getParamId();
            List<RUserParam> userParams = userParamService.lambdaQuery().eq(RUserParam::getParamId, paraId).list();
            //拿到list,取出userId
            if (CollectionUtil.isNotEmpty(userParams)) {
                Long userId = null;
                for (int i = 0; i < userParams.size(); i++) {
                    userId = userParams.get(i).getUserId();
                    ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG,JacksonUtil.toJsonString(dingTalkMessage));
                    //推送MQ
                   // WebSocketMessage msgInfo1 = new WebSocketMessage(WebSocketPushEnum.USER, userId, dingTalkMessage.toString());
                   // ServiceUtil.serviceUtil.rocketMQTemplate.syncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo1, userId.toString());
                }
                //将用户订阅信息分别放入message表和subscribe 表
                RUserSubscribe userSubscribe = new RUserSubscribe();
                RUserMessage userMessage = new RUserMessage();
                userMessage.setMessage(dingTalkMessage.getContent());
                userMessage.setTitle(dingTalkMessage.getTitle());

                //用户订阅信息
                WebSocketMessage websocketMsg = new WebSocketMessage(WebSocketPushEnum.USER, paramData.getParamId(),JacksonUtil.toJsonString(paramData) );
                ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,websocketMsg);

                messageService.saveOrUpdate(userMessage);
                userSubscribe.setUserId(userId);
                userSubscribe.setMessageId(userMessage.getId());
                userSubscribeService.saveOrUpdate(userSubscribe);
            }
        }

        //参数判读信息
        WebSocketMessage paramWebsocketMsg = new WebSocketMessage(WebSocketPushEnum.PARAM, paramData.getParamId(),JacksonUtil.toJsonString(paramData) );
        ServiceUtil.serviceUtil.rocketMQTemplate.sendOneWay(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG,paramWebsocketMsg);

        //发送消息队列
      //TimeInterval timer = DateUtil.timer();
      //log.info("耗时{}ms", timer.interval());
        //Long satellieId = paramData.getSatelliteId();
//        try {
//
//         //
//         //  WebSocketMessage msgInfo = new WebSocketMessage(WebSocketPushEnum.PARAM, satellieId, JacksonUtil.toJsonString(paramData));
//       // ServiceUtil.serviceUtil.rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo, new SendCallback() {
//
//       //      @Override
//       //      public void onSuccess(SendResult sendResult) {
//
//       //      }
//
//       //      @Override
//       //      public void onException(Throwable e) {
//
//       //      }
//       //  });
//       //
//        } catch (Exception e) {
//            log.error("发送参数数据失败", e);
//        }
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
                    Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_PARAM_PARAMID, paramData.getParamId().toString());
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
     * 类型为1 判断阈值 判断其是否超出范围
     */
    private DingTalkMessage isParaValueOutOfRange(BParamData paramData, BParamRule paramRule) {
        //判断paramvalue是否是数字;
        Number value = paramData.getParamValue();
        String[] split = paramRule.getRuleDesc().split(",");
        Double min = Double.parseDouble(split[0]);
        Double max = Double.parseDouble(split[1]);
        boolean a = ParamValidateUtil.validateThreshold(value, min, max);
        if (!a) {
            paramData.setErrorFlag((short) 1);
            return this.constructDingTalkMessage("阈值判读异常", "参数:" + paramData.getParamId() + "超出阈值", paramData.getSatelliteId());
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);

        return null;
    }

    /**
     * paramRule类型为2或3 判断源码值是否含有状态类错误
     */
    private DingTalkMessage isParaValueInErrorStatus(BParamData paramData, BParamRule bParamRule) {
        Number value = paramData.getParamValue();
        Integer ruleType = bParamRule.getRuleType();
        if (ruleType == 2) {
            String[] normalValues = bParamRule.getRuleDesc().split(",");
            boolean a = ParamValidateUtil.validateNormalStatus(value.intValue(), normalValues);
            if (!a) {
                paramData.setErrorFlag((short) 2);
                return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "不等于正常值", paramData.getSatelliteId());
            }
        } else if (ruleType == 3) {
            String[] abnormalStatus = bParamRule.getRuleDesc().split(",");
            boolean a = ParamValidateUtil.validateAbnormalStatus(value.intValue(), abnormalStatus);
            if (a) {
                paramData.setErrorFlag((short) 3);
                return this.constructDingTalkMessage("参数状态异常", "参数:" + paramData.getParamId() + "等于异常值", paramData.getSatelliteId());
            }
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        return null;
    }

    /**
     * paramRule类型为4/5/6 判断源码值是否含有随时间变化类错误
     */
    private DingTalkMessage isParaValueInErrorChange(BParamData paramData, BParamRule bParamRule) {
        Long paramId = paramData.getParamId();
        /* 若Map中不存在对应参数的工程值 则进行记录 */
        // 从redis中取历史值
        Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_PARAM_PARAMID, paramId.toString());
        BParamData bParamData = JacksonUtil.parseObject(paraDataJson.toString(), BParamData.class);
        Double preValue = bParamData.getParamValue();

        Double currentValue = paramData.getParamValue();
        if (preValue == null) {/* 若参数没有历史值则把当前值作为历史值 */
            Map<String, String> map = new HashMap<>();
            String a = paramData.toString();
            map.put(paramId.toString(), a);
            // paramValue放入redis
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE_SATELLITEID, paramId), map);
        }
        //判断
        Integer type = bParamRule.getRuleType();
        if (type == 4) {
            boolean unchanged = ParamValidateUtil.validateUnchanged(preValue, currentValue);
            if (!unchanged) {
                paramData.setErrorFlag((short) 4);
                return this.constructDingTalkMessage("随时间无变化", "参数:" + paramData.getParamId() + "等于历史值", paramData.getSatelliteId());
            }
        } else if (type == 5) {
            boolean decrease = ParamValidateUtil.validateDecrease(preValue, currentValue);
            if (!decrease) {
                paramData.setErrorFlag((short) 5);
                return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "随时间递减", paramData.getSatelliteId());
            }
        } else if (type == 6) {
            boolean increase = ParamValidateUtil.validateIncrease(preValue, currentValue);
            if (!increase) {
                paramData.setErrorFlag((short) 6);
                return this.constructDingTalkMessage("随时间变化异常", "参数:" + paramData.getParamId() + "随时间递增", paramData.getSatelliteId());
            }
        }
        //将消息数据放入数据库
        bParamDataMapper.insert(paramData);
        return null;
    }

    /**
     * 使用用户规定的计算规则对参数进行计算
     *
     * @param paramData 参数值
     * @param paramRule 参数判读规则
     * @return DingTalkMessage 钉钉消息
     */
    private DingTalkMessage doMath(BParamData paramData, BParamRule paramRule) {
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
            return this.constructDingTalkMessage("关联计算异常", "参数:" + paramData.getParamId() + "关联计算异常", paramData.getSatelliteId());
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
    private DingTalkMessage moduleAddition(BParamData paramData, BParamRule paramRule) {
        //获取历史值
        Long paramId = paramData.getParamId();
        Object paraDataJson = redisService.hGet(RedisGlobalConstant.HASH_SMC_PARAM_PARAMID, paramId.toString());
        BParamData bParamData = JacksonUtil.parseObject(paraDataJson.toString(), BParamData.class);
        Double preValue = bParamData.getParamValue();

        Double currentValue = paramData.getParamValue();
        String ruleDesc = paramRule.getRuleDesc();
        String[] split = ruleDesc.split(",");
        Long addend = Long.getLong(split[0]);
        Long circleNum = Long.getLong(split[2]);
        boolean modularAddition = ParamValidateUtil.validateModularAddition(preValue, currentValue, addend, circleNum);
        if (!modularAddition) {
            paramData.setErrorFlag((short) 8);
            return this.constructDingTalkMessage("模加类型异常", "参数:" + paramData.getParamId() + "模加类型异常", paramData.getSatelliteId());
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
