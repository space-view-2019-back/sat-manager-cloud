package com.ht.cloud.controller;


import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.WebSocketMessage;
import com.ht.cloud.model.dto.QueryParamRuleDto;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.RuleTypeEnum;
import com.ht.cloud.model.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatTelemetryConsumerFeignService;
import com.ht.cloud.utils.CacheService;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("paramRule")
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBCustomizedParamService customizedParamService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IRUserSubscribeService subscribeService;
    @Autowired
    private RocketMQService rocketMQService;
    @Autowired
    private IRUserMessageService userMessageService;
    @Autowired
    private IRUserSubscribeMessageService userSubscribeMessageService;
    @Autowired
    private SatTelemetryConsumerFeignService satTelemetryConsumerFeignService;
    @Autowired
    private UserController userController;

    private static final String RULE_MSG_FMT = "规则【%s】%s";

    /**
     * 新增或修改参数判读规则
     *
     * @param bParamRule 规则实体
     */
    @RequestMapping("saveOrUpdateParamRule")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> saveOrUpdateParamRule(@RequestBody BParamRule bParamRule) {
        BParamRule dbRule = null;
        if (ObjectUtil.isNotEmpty(bParamRule.getId())) {
            dbRule = paramRuleService.getById(bParamRule.getId());
            if (ObjectUtil.isEmpty(dbRule)) {
                return CommonResponse.error("参数错误，请仔细检查...." + bParamRule.getParaCode());
            }
        }
        CommonResponse<String> result = validateSatelliteStatus(bParamRule.getSatelliteId());
        if (!result.isStatus()) {
            return result;
        }
        BParam cachParam = paramService.getById(bParamRule.getParamId());
        if (ObjectUtil.isEmpty(cachParam)) {
            BCustomizedParam customizedParam = customizedParamService.getById(bParamRule.getParamId());
            if (ObjectUtil.isEmpty(customizedParam)) {
                return CommonResponse.error(bParamRule.getParaCode() + " 不存在，请检查....");
            }
            cachParam = BParam.convertBCustomizedParam(customizedParam);
        }
        result = checkParamRule(bParamRule);
        if (!result.isStatus()) {
            return result;
        }
        if (bParamRule.getIsAssociated()) {
            if (CollectionUtil.isNotEmpty(bParamRule.getAssociateRules())) {
                Map<String, List<BParamRule>> countMap = bParamRule.getAssociateRules().stream().collect(Collectors.groupingBy(item -> item.getParaCode()));
                for (List<BParamRule> rules : countMap.values()) {
                    if (rules.size() > 1) {
                        return CommonResponse.error("管理规则存在重复配置");
                    }
                }
                List<String> associateIds = new ArrayList<>();
                for (BParamRule associateRule : bParamRule.getAssociateRules()) {
                    BParam checkParam = paramService.getById(associateRule.getParamId());
                    if (ObjectUtil.isEmpty(checkParam)) {
                        BCustomizedParam customizedParam = customizedParamService.getById(associateRule.getParamId());
                        if (ObjectUtil.isEmpty(customizedParam)) {
                            return CommonResponse.error(associateRule.getParaCode() + " 不存在，请检查....");
                        }
                    }
                    result = checkParamRule(associateRule);
                    if (!result.isStatus()) {
                        return result;
                    }
                    associateRule.setIsAssociated(false);
                    if (null == associateRule.getStatus()) {
                        associateRule.setStatus(false);
                    }
                    associateRule.setSatelliteId(bParamRule.getSatelliteId());
                    paramRuleService.saveOrUpdate(associateRule);
                    associateIds.add(associateRule.getId().toString());
                }
                bParamRule.setAssociateRuleId(associateIds.stream().collect(Collectors.joining(",")));
            } else {
                return CommonResponse.validateError("请录入被关联规则");
            }
        } else {
            bParamRule.setAssociateRuleId("");
        }
        // 通知用户增判读变更
        RUserMessage message = new RUserMessage();
        message.setType(1);
        message.setLabel("规则变更");
        if (null == bParamRule.getId()) {
            message.setTitle(cachParam.getParaCode() + "新增规则");
            message.setMessage("规则描述：" + bParamRule.getRuleDesc());
            paramRuleService.save(bParamRule);
        } else {
            // 通知用户判读规则变更
            message.setTitle(cachParam.getParaCode() + "规则变更");
            message.setMessage("变更:【" + dbRule.getRuleDesc() + "】=>>" + bParamRule.getRuleDesc());
            paramRuleService.saveOrUpdate(bParamRule);
        }
        pushParamRuleMessage(bParamRule.getParamId(), message);
        // 刷新参数判读规则缓存
        resetParamRuleCache();
        return CommonResponse.success("");
    }

    private void transDouble(String[] ruleInfos) {
        for (String ruleInfo : ruleInfos) {
            Double.valueOf(ruleInfo);
        }
    }

    private CommonResponse<String> checkParamRule(BParamRule paramRule) {
        if (ObjectUtil.isEmpty(paramRule.getParamId())) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "缺少参数id"));
        } else if (ObjectUtil.isEmpty(paramRule.getRuleType())) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), " 缺少判读类型"));
        } else if (ObjectUtil.isEmpty(StringUtils.isAllBlank(paramRule.getRuleDesc()))) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "缺少判读描述"));
        } else if (ObjectUtil.isEmpty(null == paramRule.getSatelliteId())) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "缺少卫星id"));
        } else if (ObjectUtil.isEmpty(null == paramRule.getIsAssociated())) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "缺少是否关联"));
        }
        RuleTypeEnum ruleType = RuleTypeEnum.getEnum(paramRule.getRuleType());
        if (null == ruleType) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "判读类型错误"));
        }
        int minSize = 0, maxSize = 0;
        switch (ruleType) {

            /**
             * 1.阈值
             * 9.范围变化
             * 配置格式 1,3
             */
            case THRESHOLD:
            case RANGE_CHANGE:
                minSize = 2;
                maxSize = 2;
                break;
            /**
             * 2.状态正确
             * 3.状态不正确
             * 配置格式 1,3,4,5
             */
            case DESC_NORMAL:
            case DESC_ERROR:
                minSize = 1;
                maxSize = 20;
                break;
            /**
             * 4.随时间无变化
             * 5.随时间递减
             * 6.随时间递增
             * 配置格式 无须描述
             */
            case NO_CHANGE_OVER_TIME:
            case DECREASE_WITH_TIME:
            case INCREASE_WITH_TIME:
                paramRule.setRuleDesc(null);
                return CommonResponse.success();
            /**
             *  7.表达式计算
             *  配置格式 1==1 的 Boolean计算结果
             */
            case COMBINE_CHECK:
                // 先直接返回，不让添加
                return CommonResponse.validateError("暂不支持");
            default:
        }
        if (StrUtil.isEmpty(paramRule.getRuleDesc())) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "规则描述不符合规则"));
        }
        String[] ruleInfos = paramRule.getRuleDesc().split(",");
        try {
            if (ruleInfos.length < minSize
                    || ruleInfos.length > maxSize) {
                return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "规则描述不符合规则"));
            }
            transDouble(ruleInfos);
        } catch (Exception e) {
            return CommonResponse.validateError(String.format(RULE_MSG_FMT, paramRule.getParaName(), "规则描述不符合规则"));
        }
        return CommonResponse.success();
    }


    /**
     * 查询所有参数判读规则
     */
    @RequestMapping("queryAllRule")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> queryAllRule(Long satelliteId) {
        return queryParamRuleByCondition(satelliteId, null, null, null, null);
    }

    /**
     * 删除判读规则
     */
    @RequestMapping("/deleteParamRule")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<String> deleteParamRule(Long[] ids) {
        if (ArrayUtil.isEmpty(ids)) {
            return CommonResponse.error("参数错误");
        }
        List<Long> removeIds = Arrays.asList(ids);
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, removeIds).list();
        CommonResponse<String> result = validateSatelliteStatus(paramRules.get(0).getSatelliteId());
        if (!result.isStatus()) {
            return result;
        }
        if (ids.length != paramRules.size()) {
            return CommonResponse.error("参数错误..与库数目不一致");
        }
        List<String> removeAssList = new ArrayList<>();
        paramRules.stream().filter(item -> item.getIsAssociated()).filter(item -> StrUtil.isNotEmpty(item.getAssociateRuleId())).forEach(item -> {
            removeAssList.addAll(Arrays.asList(item.getAssociateRuleId().split(",")));
        });
        paramRuleService.lambdaUpdate().in(BParamRule::getId, removeIds).remove();
        if (CollectionUtil.isNotEmpty(removeAssList)) {
            paramRuleService.lambdaUpdate().in(BParamRule::getId, removeAssList.stream().map(item -> Long.valueOf(item)).collect(Collectors.toList())).remove();
        }
        // 通知用户判读规则被删除
        for (BParamRule paramRule : paramRules) {
            BParam param = paramService.lambdaQuery().eq(BParam::getId, paramRule.getParamId()).one();
            if (ObjectUtil.isNotEmpty(param)) {
                RUserMessage message = new RUserMessage();
                message.setType(1);
                message.setLabel("判读规则变更");
                message.setTitle(param.getParaCode() + "规则删除");
                message.setMessage(param.getParaCode() + "规则删除");
                pushParamRuleMessage(paramRule.getParamId(), message);
            }
        }
        // 刷新参数判读规则缓存
        resetParamRuleCache();
        return CommonResponse.success("");
    }


    /**
     * 根据条件查询参数判读规则
     */
    @RequestMapping("/queryParamRuleByCondition")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> queryParamRuleByCondition(Long satelliteId,
                                                       @RequestParam(value = "name", required = false) String name,
                                                       @RequestParam(value = "code", required = false) String code,
                                                       Long current, Long size) {
        // 这种情况可能有父节点
        boolean isQueryCode = StrUtil.isNotEmpty(name) || StrUtil.isNotEmpty(code);
        QueryParamRuleDto query = new QueryParamRuleDto(StrUtil.isEmpty(name) ? null : "%" + name + "%", StrUtil.isEmpty(code) ? null : "%" + code + "%", satelliteId, null, null);
        List<BParamRule> dataList = paramRuleService.queryParamRule(query);
        if (CollectionUtil.isNotEmpty(dataList)) {
            Set<Long> assSetIds = new HashSet<>();
            dataList.stream().filter(item -> item.getIsAssociated()).forEach(item -> {
                QueryParamRuleDto subQuery = new QueryParamRuleDto(item.getSatelliteId(), item.getAssociateRuleId(), item.getFakeId());
                if (StrUtil.isEmpty(subQuery.getRuleId())) {
                    return;
                }
                List<BParamRule> subPageDataList = paramRuleService.queryParamRule(subQuery);
                if (CollectionUtil.isNotEmpty(subPageDataList)) {
                    item.setAssociateRules(subPageDataList);
                    item.setAssociateRuleId(item.getAssociateRules().stream().map(ety -> ety.getId().toString()).collect(Collectors.joining(",")));
                    assSetIds.addAll(item.getAssociateRules().stream().map(ety -> ety.getId()).collect(Collectors.toList()));
                }
            });
            if (isQueryCode) {
                Map<Long, BParamRule> queryRootMap = new HashMap<>();
                dataList.forEach(item -> {
                    paramRuleService.queryParamRule(new QueryParamRuleDto(item.getSatelliteId(), "%" + item.getId() + "%")).forEach(queryItem -> {
                        queryItem.setAssociateRules(Arrays.asList(item));
                        queryRootMap.put(queryItem.getId(), queryItem);
                        assSetIds.add(item.getId());
                    });
                });
                dataList.addAll(queryRootMap.values());
            }
            Iterator<BParamRule> iterator = dataList.iterator();
            while (iterator.hasNext()) {
                BParamRule rule = iterator.next();
                if (assSetIds.contains(rule.getId())) {
                    iterator.remove();
                }
            }
        }
        return CommonResponse.success(dataList);
    }

    /**
     * @param satId
     * @return
     */
    private CommonResponse<String> validateSatelliteStatus(Long satId) {
        /*检查供应商下的卫星是否过境*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satId);
        Object objData = redisService.get(telemetryKey);
        if (null != objData) {
            Object satObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, satId.toString());
            if (null != satObj) {
                BSatellite sat = JacksonUtil.parseObject(satObj.toString(), BSatellite.class);
                return CommonResponse.error(sat.getCnName() + " 正在过境，请稍后修改");
            }
            return CommonResponse.error("卫星正在过境，请稍后修改");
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
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<List<BParamRule>> queryRuleByParamId(Long paramId) {
        List<BParamRule> paramRuleList = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        return CommonResponse.success(paramRuleList);
    }

    /**
     * 刷新参数判读规则缓存
     */
    @RequestMapping("/resetParamRuleCache")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<?> resetParamRuleCache() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            // 刷新参数判读规则缓存
            CacheService.buildParamIdRulesCache();
            try {
                satTelemetryConsumerFeignService.resetHealthMonitorCache();
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
        });
        return CommonResponse.success();
    }

    /**
     * 根据id查询判读规则
     */
    @RequestMapping("/queryParamRuleByIds")
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<List<BParamRule>> queryParamRuleByIds(Long[] ids) {
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, Arrays.asList(ids)).list();
        return CommonResponse.success(paramRules);
    }

    /**
     * 推送参数规则变更信息
     */
    public void pushParamRuleMessage(Long paramId, RUserMessage message) {
        // 通知订阅了此参数判读规则的用户
        List<RUserSubscribe> subList = subscribeService.lambdaQuery().eq(RUserSubscribe::getParamId, paramId)
                .eq(RUserSubscribe::getIsParamRuleReminder, true).list();
        if (CollectionUtil.isNotEmpty(subList)) {
            userMessageService.save(message);
            LocalDateTime now = LocalDateTime.now();
            List<RUserSubscribeMessage> addUserSubList = subList.stream().map(item -> {
                RUserSubscribeMessage addMsg = new RUserSubscribeMessage();
                addMsg.setInsertTime(now);
                addMsg.setUserId(item.getUserId());
                addMsg.setMessageId(message.getId());
                return addMsg;
            }).collect(Collectors.toList());
            userSubscribeMessageService.saveBatch(addUserSubList);
            String userSubIds = subList.stream().map(item -> item.getUserId().toString()).collect(Collectors.joining(","));
            // 推送用户
            WebSocketMessage webSocketMessage =
                    new WebSocketMessage(WebSocketPushEnum.USER, userSubIds, JacksonUtil.toJsonString(message));
            rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMessage);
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
    @SaCheckPermission(value = "未知待复核")
    public CommonResponse<?> subscribedParamRule(Long[] paramIds, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        Map<Object, Object> paramMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        // 获取用户想要查询的id集合
        List<Long> ids = new ArrayList<>(Arrays.asList(paramIds));
        List<BParamRule> rules = paramRuleService.lambdaQuery().in(BParamRule::getParamId, ids).list();
        for (BParamRule rule : rules) {
            rule.setFakeId(String.valueOf(IdUtil.getSnowflake(0, 0).nextId()));
        }
        List<RUserSubscribe> subscribes = subscribeService.lambdaQuery().eq(RUserSubscribe::getUserId, userId).list();
        // 放入是否被用户订阅,参数名 code等信息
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
                rule.setProcId(param.getProcId().getType());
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
                rule.setProcId(param.getProcId().getType());
            }
            rule.setParamId(diff);
            rule.setIsParamSubscribed(subscribeParamIds.contains(diff));
            rules.add(rule);
        }
        // 规则集合处理参数方便前端回显
        for (BParamRule rule : rules) {
            if (null == rule.getId()) {
                rule.setId(IdUtil.getSnowflake(0, 0).nextId());
            }
            rule.setFakeId(String.valueOf(IdUtil.getSnowflake(0, 0).nextId()));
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
                    paramRule.setFakeId(String.valueOf(IdUtil.getSnowflake(0, 0).nextId()));
                    Object paraObj = paramMap.get(paramRule.getParamId().toString());
                    if (null != paraObj) {
                        BParam param = JacksonUtil.parseObject(paraObj.toString(), BParam.class);
                        paramRule.setParaCode(param.getParaCode());
                        paramRule.setParaName(param.getParaName());
                        paramRule.setParamProcDesc(param.getProcDesc());
                        paramRule.setProcId(param.getProcId().getType());
                    }
                }
                rule.setAssociateRules(rules1);
            }
        }
        return CommonResponse.success(rules);
    }
}
