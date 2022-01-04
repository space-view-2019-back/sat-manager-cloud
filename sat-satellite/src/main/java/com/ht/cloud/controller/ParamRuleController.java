package com.ht.cloud.controller;


import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.ParamRuleMessageBO;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RUserSubscribe;
import com.ht.cloud.enums.RuleTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Type;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("paramRule")
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IRUserSubscribeService subscribeService;
    @Autowired
    private RocketMQService rocketMQService;
    @Autowired
    private SatHealthMonitorFeignService healthMonitorFeignService;

    /**
     * 新增或修改参数判读规则
     *
     * @param paramRule 规则实体
     * @return success
     */
    @RequestMapping("saveOrUpdateParamRule")
    public CommonResponse saveOrUpdateParamRule(@RequestParam String paramRule) {
        String paramRule1 = paramRule.replaceAll("\\\\", "");
        BParamRule bParamRule = JacksonUtil.parseObject(paramRule1, BParamRule.class);
        Map<Long, Long> satMap = new HashMap<>();
        satMap.put(bParamRule.getSatelliteId(), bParamRule.getSatelliteId());
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
        Map<Object, Object> paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        //校验入参正确性
        if (null == bParamRule.getParamId()) {
            return CommonResponse.validateError("规则{" + bParamRule.getParaName() + "} 缺少参数id");
        } else if (null == bParamRule.getRuleType()) {
            return CommonResponse.validateError("规则{" + bParamRule.getParaName() + "} 缺少判读类型");
        } else if (StringUtils.isAllBlank(bParamRule.getRuleDesc())) {
            return CommonResponse.validateError("规则{" + bParamRule.getParaName() + "} 缺少判读描述");
        } else if (null == bParamRule.getSatelliteId()) {
            return CommonResponse.validateError("规则{" + bParamRule.getParaName() + "} 缺少卫星id");
        } else if (null == bParamRule.getIsAssociated()) {
            return CommonResponse.validateError("规则{" + bParamRule.getParaName() + "} 缺少是否关联");
        }
        BParam param = null;
        Object paramObj = paramMap.get(bParamRule.getParamId().toString());
        if (null != paramObj) {
            param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
        }
        if (bParamRule.getIsAssociated()) {
            List<BParamRule> associateRules = bParamRule.getAssociateRules();
            if (CollectionUtil.isNotEmpty(associateRules)) {
                List<Long> associateIds = new ArrayList<>();
                for (BParamRule associateRule : associateRules) {
                    associateRule.setIsAssociated(null != associateRule.getAssociateRuleId());
                    if (null == associateRule.getStatus()) {
                        associateRule.setStatus(false);
                    }
                    associateRule.setSatelliteId(bParamRule.getSatelliteId());
                    if (null == associateRule.getParamId()) {
                        return CommonResponse.validateError("被关联规则{" + bParamRule.getParaName() + "} 缺少参数id");
                    } else if (null == associateRule.getRuleType()) {
                        return CommonResponse.validateError("被关联规则{" + bParamRule.getParaName() + "} 缺少判读类型");
                    } else if (StringUtils.isAllBlank(associateRule.getRuleDesc())) {
                        return CommonResponse.validateError("被关联规则{" + bParamRule.getParaName() + "} 缺少判读描述");
                    } else if (null == associateRule.getSatelliteId()) {
                        return CommonResponse.validateError("被关联规则{" + bParamRule.getParaName() + "} 缺少卫星id");
                    } else if (null == associateRule.getIsAssociated()) {
                        return CommonResponse.validateError("被关联规则{" + bParamRule.getParaName() + "} 缺少是否关联");
                    }
                    String associateId = associateRule.getAssociateRuleId();
                    if (null != associateId && !"".equals(associateId)) {
                        String[] ids = associateId.replaceAll(" ", "").split(",");
                        List<Long> associateIdss = new ArrayList<>();
                        for (String id : ids) {
                            associateIdss.add(Long.valueOf(id));
                        }
                        if (associateIdss.contains(bParamRule.getId())) {
                            return CommonResponse.validateError("被关联规则{ " + associateRule.getParaName() + " }已关联主规则{ " + param.getParaName() + " },不可循环关联");
                        }
                    }
                    paramRuleService.saveOrUpdate(associateRule);
                    associateIds.add(associateRule.getId());
                }
                bParamRule.setAssociateRuleId(StringUtils.strip(associateIds.toString(), "[]"));
            }
        }

        if (null == bParamRule.getId()) {
            bParamRule.setStatus(true);
            if (!bParamRule.getIsAssociated()) {
                bParamRule.setAssociateRuleId("");
            }
            paramRuleService.save(bParamRule);
            //通知用户新增判读规则
            ParamRuleMessageBO message = new ParamRuleMessageBO();
            message.setType(RuleTypeEnum.getEnum(bParamRule.getRuleType()).getDescription());
            if (null != param) {
                message.setParamName(param.getParaName());
            }
            message.setContent("新增判读规则");
            message.setCurrentRuleDesc(bParamRule.getRuleDesc());
            pushParamRuleMessage(bParamRule.getParamId(), message);
        } else {
            if (!bParamRule.getIsAssociated()) {
                bParamRule.setAssociateRuleId("");
            }
            paramRuleService.saveOrUpdate(bParamRule);
            //通知用户判读规则变更
            ParamRuleMessageBO message = new ParamRuleMessageBO();
            message.setContent("参数判读规则变更");
            message.setPreviousRuleDesc(bParamRule.getRuleDesc());
            message.setCurrentRuleDesc(bParamRule.getRuleDesc());
            if (null != param) {
                message.setParamName(param.getParaName());
            }
            message.setType(RuleTypeEnum.getEnum(bParamRule.getRuleType()).getDescription());
            pushParamRuleMessage(bParamRule.getParamId(), message);
        }
        //刷新参数判读规则缓存
        ServiceUtil.serviceUtil.resetParamRuleEtyCache();
        ServiceUtil.serviceUtil.resetParamRulesCache();
        healthMonitorFeignService.resetHealthMonitorCache();
        return CommonResponse.success("");
    }

    /**
     * 查询所有参数判读规则
     */
    @RequestMapping("queryAllRule")
    public CommonResponse<?> queryAllRule(Long satelliteId) {
        Map<Object, Object> paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        Map<Object, Object> paramRuleMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_RULEID);
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().eq(BParamRule::getSatelliteId, satelliteId).list();
        for (BParamRule paramRule : paramRules) {
            paramRule.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
            String associateRuleId = paramRule.getAssociateRuleId();
            List<BParamRule> rules = new ArrayList<>();
            if (null != associateRuleId && !"".equals(associateRuleId)) {
                String[] associateIds = associateRuleId.replaceAll(" ", "").split(",");
                List<Long> ids = new ArrayList<>();
                for (String associateId : associateIds) {
                    ids.add(Long.valueOf(associateId));
                }
                rules = paramRuleService.lambdaQuery().in(BParamRule::getId, ids).list();
            }
            for (BParamRule rule : rules) {
                Object paraObj = paramMap.get(rule.getParamId().toString());
                if (null != paraObj) {
                    BParam param = JacksonUtil.parseObject(paraObj.toString(), BParam.class);
                    rule.setParaName(param.getParaName());
                    rule.setParaCode(param.getParaCode());
                    rule.setParamProcDesc(param.getProcDesc());
                    rule.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
                    rule.setProcId(param.getProcId());
                }
            }
            paramRule.setAssociateRules(sort(rules));
            Object paraObj = paramMap.get(paramRule.getParamId().toString());
            if (null != paraObj) {
                BParam param = JacksonUtil.parseObject(paraObj.toString(), BParam.class);
                paramRule.setParaName(param.getParaName());
                paramRule.setParaCode(param.getParaCode());
                paramRule.setParamProcDesc(param.getProcDesc());
                paramRule.setProcId(param.getProcId());
            }
        }
        return CommonResponse.success(sort(paramRules));
    }

    /**
     * 删除判读规则
     */
    @RequestMapping("/deleteParamRule")
    public CommonResponse<String> deleteParamRule(Long[] ids) {
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, ids).list();
        Map<Long, Long> satMap = new HashMap<>();
        for (BParamRule paramRule : paramRules) {
            satMap.put(paramRule.getSatelliteId(), paramRule.getSatelliteId());
        }
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
        for (Long id : ids) {
            paramRuleService.lambdaUpdate().eq(BParamRule::getId, id).remove();
        }
        //刷新参数判读规则缓存
        ServiceUtil.serviceUtil.resetParamRuleEtyCache();
        ServiceUtil.serviceUtil.resetParamRulesCache();
        healthMonitorFeignService.resetHealthMonitorCache();
        //通知用户判读规则被删除
        for (BParamRule paramRule : paramRules) {
            BParam param = paramService.lambdaQuery().eq(BParam::getId, paramRule.getParamId()).one();
            ParamRuleMessageBO message = new ParamRuleMessageBO();
            if (null != param) {
                message.setParamName(param.getParaName());
            }
            message.setContent("删除参数判读规则");
            message.setType(RuleTypeEnum.getEnum(paramRule.getRuleType()).getDescription());
            message.setCurrentRuleDesc(paramRule.getRuleDesc());
            pushParamRuleMessage(paramRule.getParamId(), message);
        }
        return CommonResponse.success("");
    }


    /**
     * 根据条件查询参数判读规则
     */
    @RequestMapping("/queryParamRuleByCondition")
    public CommonResponse<?> queryParamRuleByCondition(Long satelliteId,
                                                       @RequestParam(value = "name", required = false) String name,
                                                       @RequestParam(value = "code", required = false) String code,
                                                       Long current, Long size, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        List<RUserSubscribe> subscribeList = subscribeService.lambdaQuery().eq(RUserSubscribe::getSatelliteId, satelliteId)
                .eq(RUserSubscribe::getUserId, userId).list();
        List<Long> subscribeParaIds = new ArrayList<>();
        for (RUserSubscribe userSubscribe : subscribeList) {
            subscribeParaIds.add(userSubscribe.getParamId());
        }
        Map<Object, Object> paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        String paramCode = "";
        if (null != code) {
            paramCode = code.toUpperCase(Locale.ROOT);
        }
        List<BParam> params = paramService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId)
                .like(null != name, BParam::getParaName, name)
                .like(null != code, BParam::getParaCode, paramCode).list();
        List<Long> paramIds = new ArrayList<>();
        for (BParam param : params) {
            paramIds.add(param.getId());
        }
        List<BParamRule> paramRules = paramRuleService.lambdaQuery()
                .eq(BParamRule::getSatelliteId, satelliteId)
                .in(CollectionUtil.isNotEmpty(paramIds), BParamRule::getParamId, paramIds).list();
        paramRules.forEach(item -> {
            item.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
            item.setIsParamSubscribed(subscribeParaIds.contains(item.getParamId()));
            Object paramObj = paramMap.get(item.getParamId().toString());
            if (null != paramObj) {
                BParam param = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
                item.setParaCode(param.getParaCode());
                item.setParaName(param.getParaName());
                item.setProcId(param.getProcId());
                String proc = param.getProcDesc();
                if (!StringUtils.isAllBlank(proc)) {
                    item.setParamProcDesc(proc);
                }
            }
            String associatrIds = item.getAssociateRuleId();
            if (null != associatrIds && !"".equals(associatrIds)) {
                String[] associateIds = associatrIds.replaceAll(" ", "").split(",");
                List<Long> ids = new ArrayList<>();
                for (String associateId : associateIds) {
                    ids.add(Long.valueOf(associateId));
                }
                List<BParamRule> rules = paramRuleService.lambdaQuery().in(BParamRule::getId, ids).list();
                rules.forEach(rule -> {
                    rule.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
                    rule.setIsParamSubscribed(subscribeParaIds.contains(rule.getParamId()));
                    Object obj = paramMap.get(rule.getParamId().toString());
                    if (null != obj) {
                        BParam param = JacksonUtil.parseObject(obj.toString(), BParam.class);
                        rule.setParaCode(param.getParaCode());
                        rule.setParaName(param.getParaName());
                        rule.setProcId(param.getProcId());
                        String proc = param.getProcDesc();
                        if (!StringUtils.isAllBlank(proc)) {
                            rule.setParamProcDesc(proc);
                        }
                    }
                });
                item.setAssociateRules(sort(rules));
            }
        });
        return CommonResponse.success(sort(paramRules));
    }

    /**
     * @param satMap
     * @return
     */
    private CommonResponse<String> validateSatelliteStatus(Map<Long, Long> satMap) {
        /*检查供应商下的卫星是否过境*/
        for (Long satId : satMap.keySet()) {
            String telemetryKey =
                    String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, satId);
            Object objData = redisService.get(telemetryKey);
            if (null != objData) {
                Object satObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, satId.toString());
                if (null != satObj) {
                    BSatellite sat = JacksonUtil.parseObject(satObj.toString(), BSatellite.class);
                    return CommonResponse.error(sat.getCnName() + " 正在过境，请稍后修改");
                }
                return CommonResponse.error("卫星正在过境，请稍后修改");
            }
        }
        return CommonResponse.success();
    }

    /**
     * 查询某个参数对应的判读规则
     *
     * @param paramId 参数ID
     * @return paramRuleList  返回参数对应的判读规则list
     */
    @RequestMapping("/queryRuleByParamId")
    public CommonResponse<List<BParamRule>> queryRuleByParamId(Long paramId) {
        List<BParamRule> paramRuleList = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        return CommonResponse.success(paramRuleList);
    }

    /**
     * 刷新参数判读规则缓存
     */
    @RequestMapping("/resetParamRuleCache")
    public CommonResponse resetParamRuleCache() {
        //刷新参数判读规则缓存
        ServiceUtil.serviceUtil.resetParamRuleEtyCache();
        ServiceUtil.serviceUtil.resetParamRulesCache();
        healthMonitorFeignService.resetHealthMonitorCache();
        return CommonResponse.success();
    }

    /**
     * 根据id查询判读规则
     */
    @RequestMapping("/queryParamRuleByIds")
    public CommonResponse<List<BParamRule>> queryParamRuleByIds(Long[] ids) {
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, ids).list();
        return CommonResponse.success(paramRules);
    }

    /**
     * 推送参数规则变更信息
     */
    public void pushParamRuleMessage(Long paramId, ParamRuleMessageBO message) {
        //通知订阅了此参数判读规则的用户
        List<RUserSubscribe> userSubscribes = subscribeService.lambdaQuery().eq(RUserSubscribe::getParamId, paramId)
                .eq(RUserSubscribe::getIsParamRuleReminder, true).list();
        for (RUserSubscribe userSubscribe : userSubscribes) {
            //推送用户
            WebSocketMessage webSocketMessage = new WebSocketMessage(WebSocketPushEnum.PARAM_RULE, userSubscribe.getUserId().toString(), message.toString());
            rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMessage);
        }
    }

    /**
     * 用户查询指定参数的判读规则信息
     *
     * @param paramIds 用户选择的参数id数组
     * @param request  request
     * @return paramRules
     */
    @RequestMapping("/subscribedParamRule")
    public CommonResponse<?> subscribedParamRule(Long[] paramIds, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        Map<Object, Object> paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        //获取用户想要查询的id集合
        List<Long> ids = new ArrayList<Long>(Arrays.asList(paramIds));
        List<BParamRule> rules = paramRuleService.lambdaQuery().in(BParamRule::getParamId, ids).list();
        for (BParamRule rule : rules) {
            rule.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
        }
        List<RUserSubscribe> subscribes = subscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).list();
        //放入是否被用户订阅,参数名 code等信息
        List<Long> ruleParamIds = new ArrayList<>();
        List<Long> subscribeParamIds = new ArrayList<>();
        for (BParamRule rule : rules) {
            ruleParamIds.add(rule.getParamId());
        }
        for (RUserSubscribe subscribe : subscribes) {
            subscribeParamIds.add(subscribe.getParamId());
        }
        /*查询出来的和已订阅的取交集,放入参数信息,其余的放入未订阅标识*/
        List<Long> intersection = new ArrayList<>();
        for (Long ruleParamId : ruleParamIds) {
            if (subscribeParamIds.contains(ruleParamId)) {
                intersection.add(ruleParamId);
            }
        }
        for (BParamRule rule : rules) {
            Object obj = paramMap.get(rule.getParamId().toString());
            if (null != obj) {
                BParam param = JacksonUtil.parseObject(obj.toString(), BParam.class);
                rule.setParaCode(param.getParaCode());
                rule.setParaName(param.getParaName());
                rule.setParamProcDesc(param.getProcDesc());
                rule.setProcId(param.getProcId());
            }
            rule.setIsParamSubscribed(intersection.contains(rule.getParamId()));
        }
        // 用户要查的和查询出来的取差集,放入参数信息和订阅信息
        List<Long> difference = new ArrayList<>();
        for (Long id : ids) {
            if (!ruleParamIds.contains(id)) {
                difference.add(id);
            }
        }
        for (Long diff : difference) {
            BParamRule rule = new BParamRule();
            Object obj = paramMap.get(diff.toString());
            if (null != obj) {
                BParam param = JacksonUtil.parseObject(obj.toString(), BParam.class);
                rule.setParaCode(param.getParaCode());
                rule.setParaName(param.getParaName());
                rule.setParamProcDesc(param.getProcDesc());
                rule.setProcId(param.getProcId());
            }
            rule.setParamId(diff);
            rule.setIsParamSubscribed(subscribeParamIds.contains(diff));
            rules.add(rule);
        }
        //规则集合处理参数方便前端回显
        for (BParamRule rule : rules) {
            if (null == rule.getId()) {
                rule.setId(IdUtil.getSnowflake(0, 0).nextId());
            }
            rule.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
            String associateRuleId = rule.getAssociateRuleId();
            if (null != associateRuleId && !"".equals(associateRuleId)) {
                String assIds = associateRuleId.replace(" ", "");
                String[] ruleIdStr = assIds.split(",");
                List<Long> ruleIds = new ArrayList<>();
                for (String s : ruleIdStr) {
                    ruleIds.add(Long.valueOf(s));
                }
                List<BParamRule> rules1 = paramRuleService.lambdaQuery().in(BParamRule::getId, ruleIds).list();
                for (BParamRule paramRule : rules1) {
                    paramRule.setIsParamSubscribed(subscribeParamIds.contains(paramRule.getParamId()));
                    paramRule.setFakeId(IdUtil.getSnowflake(0, 0).nextId());
                    Object paraObj = paramMap.get(paramRule.getParamId().toString());
                    if (null != paraObj) {
                        BParam param = JacksonUtil.parseObject(paraObj.toString(), BParam.class);
                        paramRule.setParaCode(param.getParaCode());
                        paramRule.setParaName(param.getParaName());
                        paramRule.setParamProcDesc(param.getProcDesc());
                        paramRule.setProcId(param.getProcId());
                    }
                }
                rule.setAssociateRules(rules1);
            }
        }
        return CommonResponse.success(rules);
    }

    //为规则list排序
    public List<BParamRule> sort(List<BParamRule> rules) {
        rules.sort((o1, o2) -> {
            int diff = o1.getParaCode().compareTo(o2.getParaCode());
            if (diff > 0) {
                return 1;
            } else if (diff < 0) {
                return -1;
            }
            return 0;
        });
        return rules;
    }

    @RequestMapping("/getRedisParamRuleParamId")
    public void getRedisParamRuleParamId(){
        List<BParam>params = paramService.list();
        List<Long> paramIds = new ArrayList<>();
        for (BParam param : params) {
            paramIds.add(param.getId());
        }
        int a = 1;
        int b = 1;
        Map<Object,Object> paramIdRules = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID);
        for (Long paramId : paramIds) {
            Object ruleObj = paramIdRules.get(paramId.toString());
            if (null != ruleObj){
                List<BParamRule> rules = JacksonUtil.parseObject(ruleObj.toString(), new TypeReference<List<BParamRule>>() {

                });
                if (rules.size()>1){
                    System.out.println("大于一条的数据:    "+ paramId + ":::  size   :::   " + rules.size()+" 第 "+a+" 条数据");
                    a++;
                }else if (rules.size() < 1){
                    System.out.println("没有规则的数据:    "+ paramId + ":::  size   :::   " + rules.size()+" 第 "+b+" 条数据");
                    b++;
                }
            }
        }
    }
}
